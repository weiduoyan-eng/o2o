package com.o2o.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.ContentCachingResponseWrapper;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import redis.clients.jedis.Connection;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.JedisPooled;
import redis.clients.jedis.params.SetParams;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/** Redis coordinates contenders. The transactional receipt survives a lost lease or a Redis restart. */
@Component
@ConditionalOnProperty(name="o2o.idempotency.redis.enabled", havingValue="true")
final class DistributedReplay {
    private static final Logger log = LoggerFactory.getLogger(DistributedReplay.class);
    private static final String FINISH = """
            if redis.call('get',KEYS[1]) ~= ARGV[1] then return 0 end
            if ARGV[2] == '' then return redis.call('del',KEYS[1]) end
            return redis.call('set',KEYS[1],ARGV[2],'EX',ARGV[3])
            """;
    private final JedisPooled redis;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final String prefix;

    DistributedReplay(JdbcTemplate jdbc, PlatformTransactionManager manager, ObjectMapper json,
            @Value("${o2o.idempotency.redis.host:127.0.0.1}") String host,
            @Value("${o2o.idempotency.redis.port:6379}") int port,
            @Value("${o2o.idempotency.redis.password:}") String password,
            @Value("${o2o.idempotency.redis.prefix:o2o:replay:v1:}") String prefix) {
        var config = DefaultJedisClientConfig.builder().connectionTimeoutMillis(1500).socketTimeoutMillis(2000);
        if (!password.isEmpty()) config.password(password);
        var pool = new GenericObjectPoolConfig<Connection>();
        pool.setTestOnBorrow(true);
        pool.setMaxWait(java.time.Duration.ofSeconds(2));
        this.redis = new JedisPooled(new HostAndPort(host,port),config.build(),pool);
        this.tx = new TransactionTemplate(manager);
        this.jdbc = jdbc;
        this.json = json;
        this.prefix = prefix;
    }

    // Scheduling is enabled in trade. This table is shared by all services.
    @org.springframework.scheduling.annotation.Scheduled(initialDelay = 60000, fixedDelay = 60000)
    void purgeExpiredReceipts() {
        jdbc.update("DELETE FROM t_api_receipt WHERE expires_at <= NOW() ORDER BY expires_at LIMIT 1000");
    }

    @PreDestroy
    void close() { redis.close(); }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Receipt(String fingerprint, String payload, long remaining) {}

    void execute(HttpServletRequest request, HttpServletResponse response, FilterChain chain,
                 UUID key, JsonNode body) throws IOException {
        String scope = json.writeValueAsString(new Object[]{UserContext.get(), request.getMethod(),
                request.getRequestURI(), key});
        String id = digest(scope);
        String hash = digest(json.writer().with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .writeValueAsString(json.convertValue(body, Object.class)));
        String name = prefix + id;
        String owner = "lock:" + UUID.randomUUID();
        long deadline = System.nanoTime() + 8_000_000_000L;
        try {
            while (System.nanoTime() < deadline) {
                String value = redis.get(name);
                if (value != null && value.startsWith("done:")) {
                    var data = lookup(id, false);
                    if (data != null && data.remaining > 0) {
                        replay(response,hash,data);
                        return;
                    }
                    finish(name,value,"",0);
                } else if (value == null && redis.set(name,owner,SetParams.setParams().nx().ex(30)) != null) {
                    runOwned(request,response,chain,name,owner,id,hash);
                    return;
                }
                Thread.sleep(25);
            }
            IdempotencyFilter.error(response,409,40903,"Request still processing");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            IdempotencyFilter.error(response,503,50002,"Replay interrupted");
        } catch (redis.clients.jedis.exceptions.JedisException unavailable) {
            log.warn("Redis unavailable for idempotent write");
            IdempotencyFilter.error(response,503,50002,"Replay unavailable");
        } catch (RuntimeException failure) {
            log.error("Transactional write failed for {}",request.getRequestURI(),failure);
            if (!response.isCommitted()) IdempotencyFilter.error(response,500,50001,"Write failed");
        }
    }

    private Receipt lookup(String id, boolean lock) {
        var rows = jdbc.query("SELECT fingerprint,payload,TIMESTAMPDIFF(SECOND,NOW(),expires_at) FROM t_api_receipt WHERE scope_id=?"
                        + (lock ? " FOR UPDATE" : ""),
                (rs,n) -> new Receipt(rs.getString(1),rs.getString(2),rs.getLong(3)),id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void runOwned(HttpServletRequest req, HttpServletResponse res, FilterChain chain,
                          String name, String owner, String id, String hash) throws IOException {
        var buffer = new ContentCachingResponseWrapper(res);
        Receipt committed = null;
        try {
            committed = tx.execute(status -> {
                jdbc.update("INSERT INTO t_api_receipt(scope_id,fingerprint,expires_at) VALUES(?,?,NOW()) "
                        + "ON DUPLICATE KEY UPDATE scope_id=scope_id",id,hash);
                var old = lookup(id,true);
                if (old != null && old.payload != null && old.remaining > 0) return old;
                try {
                    chain.doFilter(req,buffer);
                    var output = json.readTree(buffer.getContentAsByteArray());
                    if (buffer.getStatus()!=200 || output==null || output.path("code").asInt(-1)!=0) {
                        status.setRollbackOnly();
                        return null;
                    }
                    String payload = json.writeValueAsString(output.path("data"));
                    jdbc.update("UPDATE t_api_receipt SET fingerprint=?,payload=?,expires_at=DATE_ADD(NOW(),INTERVAL 24 HOUR) WHERE scope_id=?",
                            hash,payload,id);
                    return new Receipt(hash,payload,86400);
                } catch (Exception failure) {
                    throw new IllegalStateException(failure);
                }
            });
        } finally {
            try {
                finish(name,owner,committed==null ? "" : "done:"+owner,committed==null ? 0 : committed.remaining);
            } catch (redis.clients.jedis.exceptions.JedisException unavailable) {
                log.warn("Lost Redis lease after SQL transaction, replay will consult the receipt");
            }
        }
        if (committed != null && buffer.getContentSize()==0) replay(res,hash,committed);
        else buffer.copyBodyToResponse();
    }

    private void replay(HttpServletResponse res,String hash,Receipt receipt) throws IOException {
        if (!hash.equals(receipt.fingerprint)) {
            IdempotencyFilter.error(res,409,40903,"Same key with different payload");
            return;
        }
        res.setContentType("application/json");
        json.writeValue(res.getOutputStream(),ApiResponse.ok(json.readTree(receipt.payload)));
    }

    private void finish(String name,String owner,String value,long ttl) {
        redis.eval(FINISH,List.of(name),List.of(owner,value,Long.toString(ttl)));
    }
}
