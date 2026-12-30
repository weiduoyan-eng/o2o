package com.o2o.trade.dto;

import java.util.Map;

/**
 * POST /api/v1/notifications · 站内信 / 模板消息推送请求。
 */
public class NotificationRequest {

    private String userId;
    private String template;
    private String channel;
    private Map<String, Object> params;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTemplate() {
        return template;
    }

    public void setTemplate(String template) {
        this.template = template;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public Map<String, Object> getParams() {
        return params;
    }

    public void setParams(Map<String, Object> params) {
        this.params = params;
    }
}
