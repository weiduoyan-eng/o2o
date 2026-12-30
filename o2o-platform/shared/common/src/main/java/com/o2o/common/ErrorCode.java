package com.o2o.common;

/**
 * 全局错误码，对齐 openapi.yaml 与总体框架文档约定
 */
public enum ErrorCode {

    SUCCESS(0, "OK"),

    INVALID_PARAMETER(40001, "INVALID_PARAMETER"),
    INVALID_SIGNATURE(40002, "INVALID_SIGNATURE"),
    UNAUTHORIZED(40101, "UNAUTHORIZED"),
    FORBIDDEN(40301, "FORBIDDEN"),
    NOT_FOUND(40401, "NOT_FOUND"),
    NO_AVAILABLE_WAREHOUSE(40401, "NO_AVAILABLE_WAREHOUSE"),

    INVALID_STATE_TRANSITION(40901, "INVALID_STATE_TRANSITION"),
    INSUFFICIENT_STOCK(40902, "INSUFFICIENT_STOCK"),
    IDEMPOTENCY_CONFLICT(40903, "IDEMPOTENCY_CONFLICT"),
    ALREADY_BOUND(40904, "ALREADY_BOUND"),

    ORDER_TIMEOUT_CLOSED(41001, "ORDER_TIMEOUT_CLOSED"),

    INTERNAL_ERROR(50001, "INTERNAL_ERROR"),
    THIRD_PARTY_UNAVAILABLE(50002, "THIRD_PARTY_UNAVAILABLE"),
    THIRD_PARTY_TIMEOUT(50003, "THIRD_PARTY_TIMEOUT"),
    MOCK_SCENARIO_ERROR(50004, "MOCK_SCENARIO_ERROR");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
}
