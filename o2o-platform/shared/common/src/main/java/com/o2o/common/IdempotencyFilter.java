package com.o2o.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
public final class IdempotencyFilter extends OncePerRequestFilter {
    public static final String HEADER = "Idempotency-Key";
    private record Key(UserContext.CurrentUser actor, String path, UUID id) {}
    private record Entry(JsonNode request, JsonNode result, long expires) {}
    private final Map<Key, Entry> cache = new ConcurrentHashMap<>();
    private final Object[] locks = new Object[64];
    private final Optional<DistributedReplay> distributed;
    private final ApiContract contract;
    private final ObjectMapper mapper;

    IdempotencyFilter(ApiContract contract, ObjectMapper mapper, Optional<DistributedReplay> distributed) {
        this.distributed = distributed;
        this.contract = contract;
        this.mapper = mapper;
        Arrays.setAll(locks, i -> new Object());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        JsonNode op;
        JsonNode body;
        Key key = null;
        try {
            op = contract.operation(req);
            if (op != null && op.has("x-roles") && !allowed(op.path("x-roles"))) {
                error(res, 403, 40301, "Role not allowed");
                return;
            }
            if (op != null && (op.has("requestBody") || "POST".equals(req.getMethod()))) {
                byte[] bytes = req.getInputStream().readNBytes(1048577);
                if (bytes.length > 1048576) throw new IllegalArgumentException("body too large");
                body = bytes.length == 0 ? null : mapper.reader().with(
                        com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(bytes);
                contract.body(op, body);
                req = buffered(req, bytes);
                for (var param : op.path("parameters")) {
                    if (!"#/components/parameters/IdempotencyKey".equals(param.path("$ref").asText())) continue;
                    String raw = req.getHeader("Idempotency-Key");
                    if (raw == null || !raw.matches("(?i)[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
                        throw new IllegalArgumentException("Idempotency-Key UUID required");
                    key = new Key(UserContext.get(), req.getRequestURI(), UUID.fromString(raw));
                }
            } else body = null;
        } catch (IllegalArgumentException | com.fasterxml.jackson.core.JsonProcessingException e) {
            error(res, 400, 40001, "Invalid request: " + (e instanceof IllegalArgumentException ? e.getMessage() : "JSON"));
            return;
        }
        if (key == null) {
            chain.doFilter(req, res);
            return;
        }
        if (distributed.isPresent()) {
            distributed.get().execute(req,res,chain,key.id(),body);
            return;
        }
        // Serialize only competing writes. Failures never reserve a key.
        synchronized (locks[Math.floorMod(key.hashCode(), locks.length)]) {
            long now = System.currentTimeMillis();
            if (cache.size() % 128 == 0) cache.values().removeIf(e -> e.expires <= now);
            Entry previous = cache.get(key);
            if (previous != null && previous.expires > now) {
                if (!Objects.equals(previous.request, body)) {
                    error(res, 409, 40903, "Same key with different payload");
                    return;
                }
                res.setContentType("application/json");
                mapper.writeValue(res.getOutputStream(), ApiResponse.ok(previous.result));
                return;
            }
            var wrapper = new ContentCachingResponseWrapper(res);
            chain.doFilter(req, wrapper);
            if (wrapper.getStatus() == 200 && wrapper.getContentSize() > 0) {
                var output = mapper.readTree(wrapper.getContentAsByteArray());
                if (output.path("code").asInt(-1) == 0)
                    cache.put(key, new Entry(body, output.get("data"), now + Duration.ofHours(24).toMillis()));
            }
            wrapper.copyBodyToResponse();
        }
    }

    private static boolean allowed(JsonNode roles) {
        for (JsonNode role : roles) if (UserContext.hasRole(Role.valueOf(role.asText()))) return true;
        return false;
    }

    private static final ObjectMapper ERROR_JSON = new ObjectMapper();
    static void error(HttpServletResponse res, int status, int code, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        ERROR_JSON.writeValue(res.getOutputStream(), ApiResponse.fail(code, message));
    }

    private static HttpServletRequest buffered(HttpServletRequest request, byte[] bytes) {
        return new HttpServletRequestWrapper(request) {
            private final ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            @Override public ServletInputStream getInputStream() {
                return new ServletInputStream() {
                    public int read() { return input.read(); }
                    public int read(byte[] b, int off, int len) { return input.read(b, off, len); }
                    public boolean isFinished() { return input.available() == 0; }
                    public boolean isReady() { return true; }
                    public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException(); }
                };
            }
        };
    }

    /** Fixed-width identity for existing database unique indexes. */
    public static String scopedKey(String key, String path) {
        if (key == null) return null;
        String actor = String.valueOf(UserContext.get());
        String value = actor.length() + ":" + actor + path + ":" + key.toLowerCase(Locale.ROOT);
        return UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

}
