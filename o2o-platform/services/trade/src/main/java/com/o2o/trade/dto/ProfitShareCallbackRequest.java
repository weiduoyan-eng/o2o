package com.o2o.trade.dto;

import com.o2o.common.CallbackSignUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v2/callbacks/profit-share · V2 分账 / 回退结果回调报文。
 * shareNo 可为分账单号 PS-... 或回退单号 RB...；为空时按 orderNo 定位最近的执行单。
 */
public class ProfitShareCallbackRequest {

    private String shareNo;
    private String orderNo;
    private String result;
    private List<ProfitShareReceiver> receivers;

    public ProfitShareCallbackRequest() {}

    public String getShareNo() {
        return shareNo;
    }

    public void setShareNo(String shareNo) {
        this.shareNo = shareNo;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public List<ProfitShareReceiver> getReceivers() {
        return receivers;
    }

    public void setReceivers(List<ProfitShareReceiver> receivers) {
        this.receivers = receivers;
    }

    /** 参与验签的稳定接收方摘要，防止接收方明细被篡改 */
    public String receiversDigest() {
        if (receivers == null || receivers.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>(receivers.size());
        for (ProfitShareReceiver r : receivers) {
            if (r == null) {
                continue;
            }
            parts.add(clean(r.getPartyType()) + "|" + clean(r.getMerchantId()) + "|" + clean(r.getAmount()));
        }
        return CallbackSignUtil.joinReceiversDigest(parts);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
