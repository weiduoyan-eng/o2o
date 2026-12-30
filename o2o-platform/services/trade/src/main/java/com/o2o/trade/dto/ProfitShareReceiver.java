package com.o2o.trade.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * V2 分账接收方（二级商户）。
 */
public class ProfitShareReceiver {
    private String partyType;
    private String merchantId;
    private String amount;

    @JsonCreator
    public ProfitShareReceiver(@JsonProperty("partyType") String partyType,
                               @JsonProperty("merchantId") String merchantId,
                               @JsonProperty("amount") String amount) {
        this.partyType = partyType;
        this.merchantId = merchantId;
        this.amount = amount;
    }

    public String getPartyType() {
        return partyType;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getAmount() {
        return amount;
    }
}
