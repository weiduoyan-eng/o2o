package com.o2o.trade.dto;

import java.util.List;

/**
 * 清分流水分页响应。
 */
public class LedgerPageResponse {
    private long total;
    private List<LedgerItem> list;

    public LedgerPageResponse(long total, List<LedgerItem> list) {
        this.total = total;
        this.list = list;
    }

    public long getTotal() {
        return total;
    }

    public List<LedgerItem> getList() {
        return list;
    }
}
