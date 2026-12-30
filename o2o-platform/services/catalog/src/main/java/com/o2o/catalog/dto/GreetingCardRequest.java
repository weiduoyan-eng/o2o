package com.o2o.catalog.dto;

/**
 * POST /api/v1/greeting-cards 请求体：手写祝福贺卡内容（1-20 字）
 */
public class GreetingCardRequest {

    private String content;

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
