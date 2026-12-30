package com.o2o.trade.service;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Independent writers must not share a seconds-based counter namespace. */
@Component
final class BusinessNumber {
    private static final long EPOCH = 1704067200000L; // 2024-01-01 UTC
    private static int node;
    private static long lastTick;

    BusinessNumber(@Value("${o2o.trade.node:-1}") int instance,
                   @Value("${o2o.idempotency.redis.enabled:false}") boolean distributed) {
        if (instance > 1023 || instance < (distributed ? 0 : -1)) {
            throw new IllegalArgumentException("Assign each trade instance a unique o2o.trade.node (0..1023)");
        }
        node = Math.max(0, instance);
    }

    // 41 timestamp bits, 10 node bits, 12 sequence bits. Keep local order on clock rollback.
    static synchronized long nextId() {
        long tick = Math.max(lastTick + 1, (System.currentTimeMillis() - EPOCH) << 12);
        lastTick = tick;
        return ((tick >>> 12) << 22) | ((long) node << 12) | (tick & 4095);
    }

    static String next(String prefix) {
        // Keep IDs inside the 32-character database columns and preserve routing prefixes.
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 32 - prefix.length());
    }
}
