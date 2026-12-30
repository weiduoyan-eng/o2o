package com.o2o.identity.mock;

import com.o2o.common.ApiResponse;
import com.o2o.common.CallbackSignUtil;
import com.o2o.common.JwtUtil;
import com.o2o.common.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开发态调试身份签发（生产设 o2o.mock.enabled=false 关闭）。
 * 与 Mock Server 的 /mock/token 行为一致，便于后台 HQ/WAREHOUSE/MARKET 接口联调。
 */
@RestController
@RequestMapping("/mock")
@ConditionalOnProperty(name = "o2o.mock.enabled", havingValue = "true", matchIfMissing = true)
public class MockTokenController {

    private final JwtUtil jwtUtil;

    @Value("${o2o.jwt.expire-seconds:604800}")
    private long expireSeconds;

    @Value("${o2o.callback.secret:" + CallbackSignUtil.DEFAULT_SECRET + "}")
    private String callbackSecret;

    public MockTokenController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @GetMapping("/token")
    public ApiResponse<Map<String, Object>> token(
            @RequestParam(defaultValue = "HQ") Role role,
            @RequestParam(defaultValue = "HQ-0001") String userId) {
        String token = jwtUtil.generate(userId, role);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("userId", userId);
        data.put("role", role.name());
        data.put("expireSeconds", expireSeconds);
        return ApiResponse.ok(data);
    }

    /** 开发态三方回调签名助手，便于前端/联调构造合法 X-Sign */
    @GetMapping("/callback-sign")
    public ApiResponse<Map<String, Object>> callbackSign(
            @RequestParam String payNo,
            @RequestParam String orderNo,
            @RequestParam(defaultValue = "SUCCESS") String result,
            @RequestParam String amount,
            @RequestParam(required = false) String timestamp) {
        String ts = timestamp == null || timestamp.isBlank()
                ? String.valueOf(System.currentTimeMillis() / 1000) : timestamp.trim();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("timestamp", ts);
        data.put("sign", CallbackSignUtil.sign(callbackSecret, ts, payNo, orderNo, result, amount));
        data.put("algorithm", "HMAC-SHA256");
        return ApiResponse.ok(data);
    }

    /** 开发态退款回调签名助手（canonical 含 REFUND 类型前缀，防止与支付回调签名互串） */
    @GetMapping("/refund-callback-sign")
    public ApiResponse<Map<String, Object>> refundCallbackSign(
            @RequestParam String refundNo,
            @RequestParam String orderNo,
            @RequestParam(defaultValue = "SUCCESS") String result,
            @RequestParam String amount,
            @RequestParam(required = false) String timestamp) {
        String ts = timestamp == null || timestamp.isBlank()
                ? String.valueOf(System.currentTimeMillis() / 1000) : timestamp.trim();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("timestamp", ts);
        data.put("sign", CallbackSignUtil.signRefund(callbackSecret, ts, refundNo, orderNo, result, amount));
        data.put("algorithm", "HMAC-SHA256");
        return ApiResponse.ok(data);
    }

    /** 开发态配送回调签名助手（canonical 含 DELIVERY 类型前缀） */
    @GetMapping("/delivery-callback-sign")
    public ApiResponse<Map<String, Object>> deliveryCallbackSign(
            @RequestParam String deliveryNo,
            @RequestParam String status,
            @RequestParam(required = false) String occurredAt,
            @RequestParam(required = false) String lng,
            @RequestParam(required = false) String lat,
            @RequestParam(required = false) String timestamp) {
        String ts = timestamp == null || timestamp.isBlank()
                ? String.valueOf(System.currentTimeMillis() / 1000) : timestamp.trim();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("timestamp", ts);
        data.put("sign", CallbackSignUtil.signDelivery(callbackSecret, ts, deliveryNo, status,
                occurredAt, lng, lat));
        data.put("algorithm", "HMAC-SHA256");
        return ApiResponse.ok(data);
    }

    /** 开发态 V2 分账/回退回调签名助手（canonical 含 PROFIT_SHARE 前缀与接收方摘要） */
    @GetMapping("/profit-share-callback-sign")
    public ApiResponse<Map<String, Object>> profitShareCallbackSign(
            @RequestParam(required = false) String shareNo,
            @RequestParam(required = false) String orderNo,
            @RequestParam(defaultValue = "SUCCESS") String result,
            @RequestParam(required = false) String receivers,
            @RequestParam(required = false) String timestamp) {
        String ts = timestamp == null || timestamp.isBlank()
                ? String.valueOf(System.currentTimeMillis() / 1000) : timestamp.trim();
        String digest = receiversDigest(receivers);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("timestamp", ts);
        data.put("receiversDigest", digest);
        data.put("sign", CallbackSignUtil.signProfitShare(callbackSecret, ts,
                shareNo == null ? "" : shareNo.trim(), orderNo == null ? "" : orderNo.trim(),
                result, digest));
        data.put("algorithm", "HMAC-SHA256");
        return ApiResponse.ok(data);
    }

    /** receivers 简写：WAREHOUSE:MCH-WH-1001:6.98,MARKET:MCH-MKT-001:1.75 → 签名摘要 */
    private static String receiversDigest(String receivers) {
        if (receivers == null || receivers.isBlank()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (String item : receivers.split(",")) {
            String[] fields = item.trim().split(":", -1);
            if (fields.length >= 3) {
                parts.add(fields[0].trim() + "|" + fields[1].trim() + "|" + fields[2].trim());
            }
        }
        return CallbackSignUtil.joinReceiversDigest(parts);
    }
}
