package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.PayDataResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 发起支付：生成支付单与小程序支付参数（开发态 mock 签名）。
 * 超时订单返回 41001，非待支付状态返回 40901，重复发起同一订单返回同一支付单（幂等）。
 */
@Service
public class PayService {

    private final JdbcTemplate jdbc;
    private final OrderCancelTxService expiry;
    private final String appId;
    private final com.o2o.common.SandboxChannels channels;

    public PayService(JdbcTemplate jdbc, OrderCancelTxService expiry, com.o2o.common.SandboxChannels channels,
                      @Value("${o2o.wx.app-id:wx-app-mock-0001}") String appId) {
        this.jdbc = jdbc;
        this.expiry = expiry;
        this.appId = appId;
        this.channels=channels;
    }

    public PayDataResponse pay(String orderNo, String channel, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "login required");
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        if (channel == null || !"WECHAT_PAY".equals(channel.trim())) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "channel must be WECHAT_PAY");
        }
        String no = orderNo.trim();

        List<OrderRow> orders = jdbc.query(
                "SELECT order_no, status, pay_amount, pay_expire_at, cancel_reason FROM t_order WHERE order_no = ? AND user_id = ?",
                (rs, n) -> new OrderRow(rs.getString("order_no"), rs.getString("status"),
                        rs.getBigDecimal("pay_amount"), rs.getTimestamp("pay_expire_at"),rs.getString("cancel_reason")),
                no, userId);
        if (orders.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + no);
        }
        OrderRow order = orders.get(0);
        LocalDateTime now = LocalDateTime.now();

        if ("CANCELLED".equals(order.status()) && "PAY_TIMEOUT".equals(order.cancelReason()))
            throw new BizException(ErrorCode.ORDER_TIMEOUT_CLOSED);
        if ("PENDING_PAY".equals(order.status())
                && order.payExpireAt() != null && !order.payExpireAt().toLocalDateTime().isAfter(now)) {
            expiry.expire(no);
            throw new BizException(ErrorCode.ORDER_TIMEOUT_CLOSED,
                    "ORDER_TIMEOUT_CLOSED: pay expired, order cancelled and stock released");
        }
        if (!"PENDING_PAY".equals(order.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "order is not payable: " + order.status());
        }

        List<PaymentRow> existing = findPayment(no);
        if (!existing.isEmpty()) {
            PaymentRow payment = existing.get(0);
            if (!"INIT".equals(payment.status())) {
                throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "payment already " + payment.status());
            }
            return response(payment,order);
        }

        String payNo = channels.enabled() ? "P"+java.util.UUID.nameUUIDFromBytes(
                no.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().replace("-","").substring(0,31)
                : BusinessNumber.next("P");
        try {
            jdbc.update("INSERT INTO t_payment (id, pay_no, order_no, channel, amount, status, created_at) "
                            + "VALUES (?, ?, ?, 'WECHAT_PAY', ?, 'INIT', ?)",
                    BusinessNumber.nextId(), payNo, no, order.payAmount(), Timestamp.valueOf(now));
        } catch (DuplicateKeyException e) {
            List<PaymentRow> raced = findPayment(no);
            if (!raced.isEmpty()) {
                return response(raced.get(0),order);
            }
            throw e;
        }
        return response(new PaymentRow(payNo, "INIT", now),order);
    }

    private List<PaymentRow> findPayment(String orderNo) {
        return jdbc.query("SELECT pay_no, status, created_at FROM t_payment WHERE order_no = ?",
                (rs, n) -> new PaymentRow(rs.getString("pay_no"), rs.getString("status"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                orderNo);
    }

    private PayDataResponse response(PaymentRow payment, OrderRow order) {
        if (channels.enabled()) {
            var channel=channels.call("payment","prepay","payment:"+order.orderNo(),
                    Map.of("orderNo",order.orderNo(),"payNo",payment.payNo(),"amount",order.payAmount().toPlainString()));
            Map<String,String> params=new LinkedHashMap<>();
            for (String field : List.of("appId","timeStamp","nonceStr","package","signType","paySign"))
                params.put(field,com.o2o.common.SandboxChannels.requireText(channel,field));
            return new PayDataResponse(payment.payNo(),params);
        }
        Map<String, String> params = new LinkedHashMap<>();
        params.put("appId", appId);
        params.put("timeStamp", String.valueOf(payment.createdAt().atZone(ZoneId.systemDefault()).toEpochSecond()));
        params.put("nonceStr", payment.payNo());
        params.put("package", "prepay_id=mock_prepay_" + payment.payNo());
        params.put("signType", "RSA");
        params.put("paySign", "mockPaySign_" + payment.payNo());
        return new PayDataResponse(payment.payNo(), params);
    }

    private record OrderRow(String orderNo, String status, BigDecimal payAmount, Timestamp payExpireAt, String cancelReason) {}
    private record PaymentRow(String payNo, String status, LocalDateTime createdAt) {}
}
