package com.o2o.common;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 幂等键内存存储（Mock 环境用；生产应替换为 Redis）
 */
public class IdempotencyStore {

    private static final long TTL_SECONDS = 24 * 60 * 60;

    private final Map<String, Instant> keys = new ConcurrentHashMap<>();

    /**
     * @return true 表示首次写入，false 表示 24h 内重复
     */
    public boolean tryAcquire(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        Instant now = Instant.now();
        Instant previous = keys.putIfAbsent(key, now);
        if (previous == null) {
            return true;
        }
        if (previous.plusSeconds(TTL_SECONDS).isBefore(now)) {
            keys.put(key, now);
            return true;
        }
        return false;
    }

    public void remove(String key) {
        keys.remove(key);
    }

    public int size() {
        return keys.size();
    }
}
