package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.DeliveryTipRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * POST /api/v1/deliveries/{deliveryNo}/tip · 发单超时自动小额加价（追加小费）。
 * 内部定时任务从配置中心读取单次加价金额并调用；服务端按配置中心阈值做金额与累计上限校验，
 * 以持久化幂等键防重复追加，并落 t_delivery_tip_log 审计流水。
 */
@Service
public class DeliveryTipService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryTipService.class);

    private static final Set<String> TIPPABLE_STATUS = Set.of(
            "CREATED", "WAIT_ACCEPT", "ACCEPTED", "PICKING", "WAIT_PICKUP", "DELIVERING");
    private static final String STATUS_IN_SQL = "('CREATED','WAIT_ACCEPT','ACCEPTED','PICKING','WAIT_PICKUP','DELIVERING')";

    private final JdbcTemplate jdbc;
    private final com.o2o.common.SandboxChannels channels;
    private final BigDecimal minAmount;
    private final BigDecimal maxAmount;
    private final BigDecimal maxTotalAmount;

    public DeliveryTipService(JdbcTemplate jdbc, com.o2o.common.SandboxChannels channels,
                              @Value("${o2o.delivery.tip.min-amount:0.01}") String minAmount,
                              @Value("${o2o.delivery.tip.max-amount:5.00}") String maxAmount,
                              @Value("${o2o.delivery.tip.max-total:20.00}") String maxTotalAmount) {
        this.jdbc = jdbc;
        this.channels=channels;
        this.minAmount = new BigDecimal(minAmount).setScale(2, RoundingMode.HALF_UP);
        this.maxAmount = new BigDecimal(maxAmount).setScale(2, RoundingMode.HALF_UP);
        this.maxTotalAmount = new BigDecimal(maxTotalAmount).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional
    public void tip(String deliveryNo, DeliveryTipRequest request, String idempotencyKey) {
        if (deliveryNo == null || deliveryNo.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "deliveryNo is required");
        }
        String no = deliveryNo.trim();
        BigDecimal amount = parseAmount(request == null ? null : request.getAmount());
        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();

        // 持久化幂等：同键重复调用不重复累加小费（Filter 进程内已拦截，重启后由此兜底）
        if (key != null) {
            List<TipLogRow> logged = jdbc.query(
                    "SELECT delivery_no, amount FROM t_delivery_tip_log WHERE idempotency_key = ?",
                    (rs, n) -> new TipLogRow(rs.getString("delivery_no"), rs.getBigDecimal("amount")), key);
            if (!logged.isEmpty()) {
                if (!no.equals(logged.get(0).deliveryNo())) {
                    throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT,
                            "Idempotency-Key already used by another delivery");
                }
                log.info("Delivery tip idempotent replay: deliveryNo={}, key={}, amount={}",
                        no, key, logged.get(0).amount());
                return;
            }
        }

        List<DeliveryRow> rows = jdbc.query(
                "SELECT order_no, status, tip_amount FROM t_delivery WHERE delivery_no = ? FOR UPDATE",
                (rs, n) -> new DeliveryRow(rs.getString("order_no"), rs.getString("status"),
                        rs.getBigDecimal("tip_amount")), no);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "delivery not found: " + no);
        }
        DeliveryRow delivery = rows.get(0);
        if (!TIPPABLE_STATUS.contains(delivery.status())) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "delivery is not tippable in status: " + delivery.status());
        }

        BigDecimal currentTip = delivery.tipAmount() == null ? BigDecimal.ZERO : delivery.tipAmount();
        BigDecimal cumulative = currentTip.add(amount).setScale(2, RoundingMode.HALF_UP);
        if (cumulative.compareTo(maxTotalAmount) > 0) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "cumulative tip exceeds limit " + maxTotalAmount.toPlainString()
                            + ", current=" + currentTip.toPlainString() + ", requested=" + amount.toPlainString());
        }

        if (channels.enabled()) {
            if (key==null) throw new BizException(ErrorCode.INVALID_PARAMETER,"Sandbox tip needs an idempotency key");
            var result=channels.call("delivery","tip","tip:"+key,
                    java.util.Map.of("deliveryNo",no,"amount",amount.toPlainString()));
            if (!result.path("accepted").asBoolean()) throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE);
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = jdbc.update(
                "UPDATE t_delivery SET tip_amount = ?, updated_at = ? "
                        + "WHERE delivery_no = ? AND status IN " + STATUS_IN_SQL,
                cumulative, Timestamp.valueOf(now), no);
        if (updated != 1) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "delivery status changed concurrently: " + no);
        }

        jdbc.update("INSERT INTO t_delivery_tip_log "
                        + "(id, delivery_no, order_no, amount, cumulative_amount, idempotency_key, reason, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), no, delivery.orderNo(), amount, cumulative, key,
                "RIDER_TIMEOUT_AUTO_TIP", Timestamp.valueOf(now));
        log.info("Delivery tip applied: deliveryNo={}, amount={}, cumulative={}", no, amount, cumulative);
    }

    private BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "amount is required");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "invalid amount: " + raw);
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0 || value.scale() > 2) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "amount must be positive with at most 2 decimals");
        }
        if (value.compareTo(minAmount) < 0 || value.compareTo(maxAmount) > 0) {
            throw new BizException(ErrorCode.INVALID_PARAMETER,
                    "amount out of config range [" + minAmount.toPlainString() + ", "
                            + maxAmount.toPlainString() + "]");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private record DeliveryRow(String orderNo, String status, BigDecimal tipAmount) {}
    private record TipLogRow(String deliveryNo, BigDecimal amount) {}
}
