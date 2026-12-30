package com.o2o.common;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/**
 * 三方回调签名（开发态 HMAC-SHA256，生产对接微信支付/跑腿平台时替换为对应验签算法）。
 * 支付回调 canonical = timestamp \n payNo \n orderNo \n result \n amount
 * 退款回调 canonical = timestamp \n REFUND \n refundNo \n orderNo \n result \n amount
 * 配送回调 canonical = timestamp \n DELIVERY \n deliveryNo \n status \n occurredAt \n lng \n lat
 * V2 分账回调 canonical = timestamp \n PROFIT_SHARE \n shareNo \n orderNo \n result \n receiversDigest
 * （退款/配送/分账回调带类型前缀，防止支付回调签名跨类型重放）
 */
public final class CallbackSignUtil {

    public static final String DEFAULT_SECRET = "o2o-dev-callback-secret";
    public static final long TOLERANCE_SECONDS = 300;
    private static final String ALGORITHM = "HmacSHA256";

    private CallbackSignUtil() {}

    public static String sign(String secret, String timestamp, String payNo, String orderNo,
                              String result, String amount) {
        String canonical = String.join("\n",
                safe(timestamp), safe(payNo), safe(orderNo), safe(result), safe(amount));
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec((secret == null ? DEFAULT_SECRET : secret).getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("failed to sign callback", e);
        }
    }

    public static boolean verify(String secret, String timestamp, String payNo, String orderNo,
                                 String result, String amount, String sign) {
        if (timestamp == null || timestamp.isBlank() || sign == null || sign.isBlank()) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - ts) > TOLERANCE_SECONDS) {
            return false;
        }
        String expected = sign(secret, timestamp.trim(), payNo, orderNo, result, amount);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static String signRefund(String secret, String timestamp, String refundNo, String orderNo,
                                    String result, String amount) {
        String canonical = String.join("\n",
                safe(timestamp), "REFUND", safe(refundNo), safe(orderNo), safe(result), safe(amount));
        return hmac(secret, canonical);
    }

    public static boolean verifyRefund(String secret, String timestamp, String refundNo, String orderNo,
                                       String result, String amount, String sign) {
        if (timestamp == null || timestamp.isBlank() || sign == null || sign.isBlank()) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - ts) > TOLERANCE_SECONDS) {
            return false;
        }
        String expected = signRefund(secret, timestamp.trim(), refundNo, orderNo, result, amount);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static String signDelivery(String secret, String timestamp, String deliveryNo, String status,
                                      String occurredAt, String lng, String lat) {
        String canonical = String.join("\n",
                safe(timestamp), "DELIVERY", safe(deliveryNo), safe(status),
                safe(occurredAt), safe(lng), safe(lat));
        return hmac(secret, canonical);
    }

    public static boolean verifyDelivery(String secret, String timestamp, String deliveryNo, String status,
                                         String occurredAt, String lng, String lat, String sign) {
        if (timestamp == null || timestamp.isBlank() || sign == null || sign.isBlank()) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - ts) > TOLERANCE_SECONDS) {
            return false;
        }
        String expected = signDelivery(secret, timestamp.trim(), deliveryNo, status, occurredAt, lng, lat);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static String signProfitShare(String secret, String timestamp, String shareNo, String orderNo,
                                         String result, String receiversDigest) {
        String canonical = String.join("\n",
                safe(timestamp), "PROFIT_SHARE", safe(shareNo), safe(orderNo),
                safe(result), safe(receiversDigest));
        return hmac(secret, canonical);
    }

    public static boolean verifyProfitShare(String secret, String timestamp, String shareNo, String orderNo,
                                            String result, String receiversDigest, String sign) {
        if (timestamp == null || timestamp.isBlank() || sign == null || sign.isBlank()) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - ts) > TOLERANCE_SECONDS) {
            return false;
        }
        String expected = signProfitShare(secret, timestamp.trim(), shareNo, orderNo, result, receiversDigest);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    private static String hmac(String secret, String canonical) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec((secret == null ? DEFAULT_SECRET : secret).getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("failed to sign callback", e);
        }
    }

    /** 分账接收方摘要：每个元素为 partyType|merchantId|amount，按回调顺序以逗号连接 */
    public static String joinReceiversDigest(List<String> receiverParts) {
        return receiverParts == null || receiverParts.isEmpty() ? "" : String.join(",", receiverParts);
    }

    public static boolean timestampValid(String timestamp) {
        if (timestamp == null || timestamp.isBlank()) {
            return false;
        }
        try {
            long ts = Long.parseLong(timestamp.trim());
            return Math.abs(System.currentTimeMillis() / 1000 - ts) <= TOLERANCE_SECONDS;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
