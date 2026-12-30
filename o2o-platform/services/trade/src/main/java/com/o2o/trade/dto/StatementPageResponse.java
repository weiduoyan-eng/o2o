package com.o2o.trade.dto;

import java.util.List;

/**
 * 多方对账单分页响应。
 */
public class StatementPageResponse {
    private long total;
    private List<StatementItem> list;

    public StatementPageResponse(long total, List<StatementItem> list) {
        this.total = total;
        this.list = list;
    }

    public long getTotal() {
        return total;
    }

    public List<StatementItem> getList() {
        return list;
    }
}
