package com.o2o.catalog.dto;

/**
 * POST /api/v1/greeting-cards 响应：内容校验通过并暂存，随订单快照固化
 */
public class GreetingCardResponse {

    private final boolean saved;
    private final int length;

    public GreetingCardResponse(boolean saved, int length) {
        this.saved = saved;
        this.length = length;
    }

    public boolean isSaved() {
        return saved;
    }

    public int getLength() {
        return length;
    }
}
