package com.o2o.trade.service;

import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.trade.dto.AddressDto;
import com.o2o.trade.dto.DeliveryCreateRequest;
import com.o2o.trade.dto.DeliveryCreateResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * POST /api/v1/deliveries · 内部/后台创建三方跑腿配送单。
 * 未指定 provider 时按主运力 PAOTUI-A → 备用运力 PAOTUI-B 路由；
 * 单个运力连续失败自动重试并切换备用运力，全部失败抛出 50002（HTTP 503）。
 * 开发态可通过请求头 X-Mock-Fail-Provider（ALL / PRIMARY / PAOTUI-A / PAOTUI-B）注入失败。
 */
@Service
public class DeliveryCreateService {

    private static final String PRIMARY = "PAOTUI-A";
    private static final String BACKUP = "PAOTUI-B";
    private static final Set<String> PROVIDERS = Set.of(PRIMARY, BACKUP);
    private static final Set<String> DELIVERABLE_STATUS = Set.of("WAIT_ACCEPT", "PICKING", "WAIT_PICKUP", "DELIVERING");
    private static final double EARTH_RADIUS_M = 6_371_000.0;

    private final JdbcTemplate jdbc;
    private final int maxAttemptsPerProvider;
    private final boolean mockEnabled;
    private final SandboxDelivery sandbox;
    private final String failProviderConfig;

    public DeliveryCreateService(JdbcTemplate jdbc, SandboxDelivery sandbox,
                                 @Value("${o2o.delivery.max-attempts-per-provider:2}") int maxAttemptsPerProvider,
                                 @Value("${o2o.mock.enabled:true}") boolean mockEnabled,
                                 @Value("${o2o.delivery.fail-provider:}") String failProviderConfig) {
        this.jdbc = jdbc;
        this.sandbox=sandbox;
        this.maxAttemptsPerProvider = Math.max(1, maxAttemptsPerProvider);
        this.mockEnabled = mockEnabled;
        this.failProviderConfig = failProviderConfig == null ? "" : failProviderConfig.trim();
    }

    @org.springframework.transaction.annotation.Transactional
    public DeliveryCreateResponse create(DeliveryCreateRequest request, String failProviderHeader) {
        if (request == null || request.getOrderNo() == null || request.getOrderNo().isBlank()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "orderNo is required");
        }
        String orderNo = request.getOrderNo().trim();
        validateAddress(request.getPickupAddress(), "pickupAddress");
        validateAddress(request.getDeliveryAddress(), "deliveryAddress");

        String providerParam = request.getProvider() == null || request.getProvider().isBlank()
                ? null : request.getProvider().trim().toUpperCase(Locale.ROOT);
        if (providerParam != null && !PROVIDERS.contains(providerParam)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "unsupported provider: " + providerParam);
        }

        List<String> orderStatuses = jdbc.query(
                "SELECT status FROM t_order WHERE order_no = ? FOR UPDATE",
                (rs, n) -> rs.getString("status"), orderNo);
        if (orderStatuses.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "order not found: " + orderNo);
        }
        if (!DELIVERABLE_STATUS.contains(orderStatuses.get(0))) {
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,
                    "order is not deliverable in status: " + orderStatuses.get(0));
        }

        // 幂等：同一订单已有有效配送单时直接返回，避免重复发单
        List<DeliveryRow> existing = jdbc.query(
                "SELECT delivery_no, provider, status, eta_minutes, fee, attempts FROM t_delivery "
                        + "WHERE order_no = ? AND status <> 'CANCELLED' ORDER BY id DESC LIMIT 1 FOR UPDATE",
                (rs, n) -> new DeliveryRow(rs.getString("delivery_no"), rs.getString("provider"),
                        rs.getString("status"), rs.getInt("eta_minutes"), rs.getBigDecimal("fee"),
                        rs.getInt("attempts")),
                orderNo);
        if (!existing.isEmpty()) {
            DeliveryRow d = existing.get(0);
            return new DeliveryCreateResponse(d.deliveryNo(), d.provider(), d.status(),
                    d.etaMinutes(), money(d.fee()), d.attempts(), false);
        }

        String failProvider = mockEnabled
                ? (failProviderHeader != null && !failProviderHeader.isBlank()
                        ? failProviderHeader.trim().toUpperCase(Locale.ROOT) : failProviderConfig.toUpperCase(Locale.ROOT))
                : "";
        List<String> chain = providerParam == null ? List.of(PRIMARY, BACKUP) : List.of(providerParam);
        int totalAttempts = 0;
        String chosenProvider = null;
        String lastReason = null;

        SandboxDelivery.Dispatch dispatch = sandbox.enabled() ? sandbox.dispatch(orderNo,providerParam) : null;
        if (dispatch!=null) {
            chosenProvider=dispatch.provider();
            totalAttempts=dispatch.attempts();
        } else for (String provider : chain) {
            for (int attempt = 1; attempt <= maxAttemptsPerProvider; attempt++) {
                totalAttempts++;
                String reason = simulateFailure(provider, failProvider);
                if (reason == null) {
                    chosenProvider = provider;
                    break;
                }
                lastReason = reason;
                jdbc.update("INSERT INTO t_delivery_attempt (id, order_no, provider, attempt_no, status, reason, created_at) "
                                + "VALUES (?, ?, ?, ?, 'FAILED', ?, ?)",
                        BusinessNumber.nextId(), orderNo, provider, totalAttempts, reason,
                        Timestamp.valueOf(LocalDateTime.now()));
            }
            if (chosenProvider != null) {
                break;
            }
        }
        if (chosenProvider == null) {
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,
                    "THIRD_PARTY_UNAVAILABLE after " + totalAttempts + " attempts: " + lastReason);
        }

        int etaMinutes = estimateMinutes(request.getPickupAddress(), request.getDeliveryAddress());
        BigDecimal fee = estimateFee(request.getPickupAddress(), request.getDeliveryAddress());
        LocalDateTime now = LocalDateTime.now();
        String deliveryNo = dispatch==null ? BusinessNumber.next("D") : dispatch.no();
        jdbc.update("INSERT INTO t_delivery (id, delivery_no, order_no, provider, status, attempts, "
                        + "fee, eta_minutes, eta_at, created_at) VALUES (?, ?, ?, ?, 'WAIT_ACCEPT', ?, ?, ?, ?, ?)",
                BusinessNumber.nextId(), deliveryNo, orderNo, chosenProvider, totalAttempts,
                fee, etaMinutes, Timestamp.valueOf(now.plusMinutes(etaMinutes)), Timestamp.valueOf(now));
        jdbc.update("INSERT INTO t_delivery_attempt (id, order_no, provider, attempt_no, status, reason, created_at) "
                        + "VALUES (?, ?, ?, ?, 'SUCCESS', 'DISPATCHED', ?)",
                BusinessNumber.nextId(), orderNo, chosenProvider, totalAttempts,
                Timestamp.valueOf(now));
        return new DeliveryCreateResponse(deliveryNo, chosenProvider, "WAIT_ACCEPT",
                etaMinutes, money(fee), totalAttempts, !chain.get(0).equals(chosenProvider));
    }

    private String simulateFailure(String provider, String failProvider) {
        if (failProvider.isEmpty()) {
            return null;
        }
        if ("ALL".equals(failProvider)) {
            return "THIRD_PARTY_UNAVAILABLE";
        }
        if ("PRIMARY".equals(failProvider)) {
            return PRIMARY.equals(provider) ? "THIRD_PARTY_TIMEOUT" : null;
        }
        if ("BACKUP".equals(failProvider)) {
            return BACKUP.equals(provider) ? "THIRD_PARTY_TIMEOUT" : null;
        }
        return failProvider.equals(provider) ? "THIRD_PARTY_UNAVAILABLE" : null;
    }

    private static void validateAddress(AddressDto address, String name) {
        if (address == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, name + " is required");
        }
        if (blank(address.getReceiver()) || blank(address.getPhone()) || blank(address.getDetail())) {
            throw new BizException(ErrorCode.INVALID_PARAMETER,
                    name + " requires receiver, phone and detail");
        }
        if (address.getLng() != null && (address.getLng() < -180 || address.getLng() > 180)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, name + ".lng out of range");
        }
        if (address.getLat() != null && (address.getLat() < -90 || address.getLat() > 90)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, name + ".lat out of range");
        }
    }

    private static int estimateMinutes(AddressDto from, AddressDto to) {
        Double distance = distanceMeters(from, to);
        if (distance == null) {
            return 28;
        }
        return (int) Math.max(10, Math.min(90, Math.round(distance / 320.0) + 8));
    }

    private static BigDecimal estimateFee(AddressDto from, AddressDto to) {
        Double distance = distanceMeters(from, to);
        if (distance == null) {
            return new BigDecimal("5.00");
        }
        double extraKm = Math.max(0.0, distance / 1000.0 - 3.0);
        return new BigDecimal("5.00").add(BigDecimal.valueOf(Math.ceil(extraKm)))
                .min(new BigDecimal("20.00")).setScale(2, RoundingMode.HALF_UP);
    }

    private static Double distanceMeters(AddressDto from, AddressDto to) {
        if (from.getLng() == null || from.getLat() == null || to.getLng() == null || to.getLat() == null) {
            return null;
        }
        double dLat = Math.toRadians(to.getLat() - from.getLat());
        double dLng = Math.toRadians(to.getLng() - from.getLng());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(from.getLat())) * Math.cos(Math.toRadians(to.getLat()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String money(BigDecimal value) {
        return value == null ? "5.00" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private record DeliveryRow(String deliveryNo, String provider, String status,
                               int etaMinutes, BigDecimal fee, int attempts) {}
}
