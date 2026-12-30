package com.o2o.mock;

import com.o2o.common.ErrorCode;

/**
 * Mock 场景枚举。通过请求头 X-Mock-Scenario 切换，alias 为对外 Header 值。
 */
public enum Scenario {

    SUCCESS(null, null, "success"),
    BIZ_ERROR(ErrorCode.INVALID_STATE_TRANSITION, "MOCK_SCENARIO_ERROR: business failure", "biz-error"),
    TIMEOUT(ErrorCode.THIRD_PARTY_TIMEOUT, "THIRD_PARTY_TIMEOUT: simulated timeout", "timeout"),
    UNAVAILABLE(ErrorCode.THIRD_PARTY_UNAVAILABLE, "THIRD_PARTY_UNAVAILABLE: simulated outage", "unavailable"),
    INSUFFICIENT_STOCK(ErrorCode.INSUFFICIENT_STOCK, "INSUFFICIENT_STOCK: simulated stock out", "insufficient-stock"),
    NO_AVAILABLE_WAREHOUSE(ErrorCode.NO_AVAILABLE_WAREHOUSE,
            "NO_AVAILABLE_WAREHOUSE: no warehouse covers this area", "no-warehouse"),
    UNAUTHORIZED(ErrorCode.UNAUTHORIZED, "UNAUTHORIZED: simulated token failure", "unauthorized"),
    STATE_CONFLICT(ErrorCode.INVALID_STATE_TRANSITION, "INVALID_STATE_TRANSITION: simulated conflict", "state-conflict"),
    ORDER_TIMEOUT(ErrorCode.ORDER_TIMEOUT_CLOSED, "ORDER_TIMEOUT_CLOSED: simulated order timeout", "order-timeout"),
    ALREADY_BOUND(ErrorCode.ALREADY_BOUND, "ALREADY_BOUND: referral already bound", "already-bound");

    private final ErrorCode errorCode;
    private final String message;
    private final String alias;

    Scenario(ErrorCode errorCode, String message, String alias) {
        this.errorCode = errorCode;
        this.message = message;
        this.alias = alias;
    }

    public ErrorCode getErrorCode() { return errorCode; }
    public String getMessage() { return message; }
    public String getAlias() { return alias; }
}
