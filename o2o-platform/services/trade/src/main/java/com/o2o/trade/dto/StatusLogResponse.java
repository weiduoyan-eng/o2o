package com.o2o.trade.dto;

import java.util.List;

/**
 * GET /api/v1/orders/{orderNo}/status-log 响应体：total + 按时间正序的流转记录。
 */
public record StatusLogResponse(int total, List<Item> list) {

    public record Item(String fromStatus, String toStatus, String operator, String remark, String createdAt) {}
}
