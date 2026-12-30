package com.o2o.trade.dto;

/**
 * POST /api/v1/orders/{orderNo}/pay 请求体
 */
public class PayRequest {

    private String channel;

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}
