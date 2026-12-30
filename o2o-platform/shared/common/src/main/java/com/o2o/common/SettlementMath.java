package com.o2o.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Original amounts and refunds are allocated in the same order, never by row ID. */
public final class SettlementMath {
    private SettlementMath() {}
    public static final List<String> PARTIES = List.of("WAREHOUSE","MARKET","HQ");
    public static final Map<String,BigDecimal> STANDARD = Map.of("WAREHOUSE", new BigDecimal("0.20"),
            "MARKET", new BigDecimal("0.05"), "HQ", new BigDecimal("0.75"));

    public static Map<String,BigDecimal> snapshot(ObjectMapper mapper, String json) {
        try {
            Map<String,BigDecimal> values = mapper.readValue(json, new TypeReference<>() {});
            Map<String,BigDecimal> ratios = new LinkedHashMap<>();
            for (String party : PARTIES) {
                var ratio = values.get(party.toLowerCase(Locale.ROOT)).setScale(4,RoundingMode.UNNECESSARY);
                if (ratio.signum() < 0) throw new IllegalArgumentException();
                ratios.put(party,ratio);
            }
            if (ratios.values().stream().reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(BigDecimal.ONE)!=0)
                throw new IllegalArgumentException();
            return ratios;
        } catch (Exception invalid) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Invalid settlement ratio snapshot");
        }
    }

    public static Map<String,BigDecimal> allocate(BigDecimal total, Map<String,BigDecimal> ratios) {
        BigDecimal remaining = total.setScale(2,RoundingMode.UNNECESSARY);
        if (remaining.signum()<0) throw new IllegalArgumentException("Negative amount");
        var amounts = new LinkedHashMap<String,BigDecimal>();
        for (String party : PARTIES) {
            BigDecimal amount = party.equals("HQ") ? remaining :
                    total.multiply(ratios.get(party)).setScale(2,RoundingMode.HALF_UP).min(remaining);
            amounts.put(party,amount);
            remaining = remaining.subtract(amount);
        }
        return amounts;
    }

    public static Map<String,BigDecimal> reverse(BigDecimal refund, Map<String,BigDecimal> ratios,
                                                  Map<String,BigDecimal> gross) {
        var amounts = allocate(refund,ratios);
        BigDecimal left = refund;
        for (String party : PARTIES) {
            amounts.put(party,amounts.get(party).min(gross.get(party)));
            left = left.subtract(amounts.get(party));
        }
        // A one-cent rounding discontinuity must not overdraw any original entry.
        for (String party : List.of("HQ","WAREHOUSE","MARKET")) {
            var extra = left.min(gross.get(party).subtract(amounts.get(party)));
            amounts.put(party,amounts.get(party).add(extra));
            left = left.subtract(extra);
        }
        if (left.signum()!=0) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Refund exceeds ledger");
        return amounts;
    }
}
