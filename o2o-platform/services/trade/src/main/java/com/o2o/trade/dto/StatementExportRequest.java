package com.o2o.trade.dto;

/**
 * POST /api/v1/settlements/statements/export 请求体。
 */
public class StatementExportRequest {
    private String period;
    private String partyId;
    private String format;

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getPartyId() {
        return partyId;
    }

    public void setPartyId(String partyId) {
        this.partyId = partyId;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }
}
