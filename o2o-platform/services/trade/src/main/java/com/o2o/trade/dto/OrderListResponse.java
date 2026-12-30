package com.o2o.trade.dto;

import java.util.List;

/**
 * GET /api/v1/orders 响应 data
 */
public class OrderListResponse {

    private final long total;
    private final List<OrderData> list;

    public OrderListResponse(long total, List<OrderData> list) {
        this.total = total;
        this.list = list;
    }

    public long getTotal() { return total; }
    public List<OrderData> getList() { return list; }
}
