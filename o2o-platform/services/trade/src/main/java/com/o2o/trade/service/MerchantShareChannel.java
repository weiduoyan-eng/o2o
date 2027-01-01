package com.o2o.trade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.o2o.common.BizException;
import com.o2o.common.ErrorCode;
import com.o2o.common.SandboxChannels;
import com.o2o.trade.dto.ProfitShareExecuteRequest.MerchantApplication;
import com.o2o.trade.dto.ProfitShareReceiver;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MerchantShareChannel {
    private final SandboxChannels channels;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public MerchantShareChannel(SandboxChannels channels, JdbcTemplate jdbc, ObjectMapper json) {
        this.channels=channels;
        this.jdbc=jdbc;
        this.json=json;
    }

    public boolean enabled() { return channels.enabled(); }

    @Transactional
    public Map<String,Object> onboard(String order, MerchantApplication application) {
        String party=application.partyType();
        String reference=application.applicationRef();
        if (party==null || !Set.of("WAREHOUSE","MARKET").contains(party)
                || reference==null || !reference.matches("[A-Za-z0-9_-]{1,64}"))
            throw new BizException(ErrorCode.INVALID_PARAMETER,"Invalid merchant application");
        var parties=jdbc.queryForList("SELECT party_id FROM t_settlement_ledger WHERE order_no=? AND party_type=?",
                String.class,order,party);
        if (parties.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND,"Settlement party not found");
        String partyId=parties.get(0);
        // Reserve the party before contacting the bridge to prevent two simultaneous onboarding submissions.
        jdbc.update("INSERT INTO t_secondary_merchant(party_id,application_ref,status) VALUES(?,?,'PENDING') "
                + "ON DUPLICATE KEY UPDATE party_id=party_id",partyId,reference);
        var rows=jdbc.queryForList("SELECT application_ref,merchant_id,status FROM t_secondary_merchant WHERE party_id=? FOR UPDATE",partyId);
        if (rows.isEmpty() || !reference.equals(rows.get(0).get("application_ref")))
            throw new BizException(ErrorCode.IDEMPOTENCY_CONFLICT,"Another application owns the party or reference");
        var previous=rows.get(0);
        String status=previous.get("status").toString();
        String merchant=(String)previous.get("merchant_id");
        if (!Set.of("ACTIVE","REJECTED").contains(status)) {
            var result=enabled() ? channels.call("settlement","onboard","merchant:"+partyId+":"+reference,
                    Map.of("partyId",partyId,"applicationRef",reference)) : null;
            status=result==null ? "ACTIVE" : SandboxChannels.requireText(result,"status");
            if (!Set.of("PENDING","ACTIVE","REJECTED").contains(status))
                throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid merchant status");
            if ("ACTIVE".equals(status)) {
                merchant=result==null ? "MCH-"+partyId : SandboxChannels.requireText(result,"merchantId");
                if (!merchant.matches("[A-Za-z0-9_-]{1,64}")) throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid merchant ID");
            }
            jdbc.update("UPDATE t_secondary_merchant SET status=?,merchant_id=?,updated_at=CURRENT_TIMESTAMP WHERE party_id=?",
                    status,merchant,partyId);
        }
        var output=new LinkedHashMap<String,Object>();
        output.put("orderNo",order);
        output.put("partyId",partyId);
        output.put("merchantId",merchant);
        output.put("status",status);
        return output;
    }

    String receiver(String partyId) {
        var rows=jdbc.queryForList("SELECT merchant_id FROM t_secondary_merchant WHERE party_id=? AND status='ACTIVE'",
                String.class,partyId);
        if (!rows.isEmpty()) return rows.get(0);
        if (!enabled()) return "MCH-"+partyId;
        throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Secondary merchant is not active");
    }

    void submit(String no,String shareNo,List<ProfitShareReceiver> receivers) {
        if (!enabled()) return;
        var result=channels.call("settlement","share","share:"+no,
                Map.of("orderNo",no,"payNo",originalPayment(no),"shareNo",shareNo,"receivers",receivers));
        if (!result.path("accepted").asBoolean())
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Share submission not acknowledged");
    }

    void returnFunds(String order,String refundNo,Map<String,BigDecimal> amounts) {
        if (!enabled()) return;
        var rows=jdbc.queryForList("SELECT share_no,status,receivers_json FROM t_profit_share_execution WHERE order_no=? FOR UPDATE",order);
        if (rows.isEmpty()) return;
        var execution=rows.get(0);
        if ("SUBMITTED".equals(execution.get("status")))
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Await share result before requesting return");
        if (!"SUCCESS".equals(execution.get("status"))) return;
        var planned=flows(read(execution.get("receivers_json")),"amount");
        var returned=flowsForRefund(planned,amounts);
        if (returned.isEmpty()) return;
        var result=channels.call("settlement","return","return:"+refundNo,
                Map.of("orderNo",order,"payNo",originalPayment(order),"refundNo",refundNo,
                        "shareNo",execution.get("share_no"),"receivers",returned));
        if (!result.path("accepted").asBoolean() || !"SUCCESS".equals(result.path("status").asText()))
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Return is not confirmed");
        if (!canonical(returned).equals(flows(result.path("receivers"),"amount")))
            throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Return receipt does not match original recipients");
    }

    private String originalPayment(String order) {
        var payments=jdbc.queryForList("SELECT pay_no FROM t_payment WHERE order_no=? AND status='SUCCESS'",String.class,order);
        if (payments.size()!=1) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Expected one successful original payment");
        return payments.get(0);
    }

    public Map<String,Object> reconcile(String order) {
        var rows=jdbc.queryForList("SELECT share_no,status,receivers_json FROM t_profit_share_execution WHERE order_no=?",order);
        if (rows.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND,"Share execution not found");
        var execution=rows.get(0);
        String shareNo=execution.get("share_no").toString();
        var planned=flows(read(execution.get("receivers_json")),"amount");
        var reversed=new HashMap<String,BigDecimal>();
        var refunds=jdbc.queryForList("SELECT refund_no,party_type,amount FROM t_profit_share_rollback WHERE order_no=? AND status='ROLLBACKED'",order);
        for (var row : refunds) reversed.put(row.get("party_type").toString(),(BigDecimal)row.get("amount"));
        var expectedReturn=canonical(flowsForRefund(planned,reversed));
        var result=enabled() ? channels.call("settlement","statement","statement:"+order,
                Map.of("orderNo",order,"shareNo",shareNo)) : null;
        boolean balanced="SUCCESS".equals(execution.get("status"));
        if (result!=null) {
            String expectedRefund=refunds.isEmpty() ? "" : refunds.get(0).get("refund_no").toString();
            balanced &= shareNo.equals(result.path("shareNo").asText())
                    && "SUCCESS".equals(result.path("status").asText())
                    && planned.equals(flows(result.path("shares"),"amount"))
                    && expectedReturn.equals(flows(result.path("returns"),"amount"))
                    && (expectedReturn.isEmpty() || expectedRefund.equals(result.path("refundNo").asText()));
        }
        return Map.of("orderNo",order,"shareNo",shareNo,"status",balanced?"BALANCED":"MISMATCH");
    }

    private JsonNode read(Object stored) {
        try { return json.readTree(String.valueOf(stored)); }
        catch (Exception invalid) { throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Invalid local share record"); }
    }

    private static Map<String,BigDecimal> flows(JsonNode rows,String amountField) {
        var result=new TreeMap<String,BigDecimal>();
        if (!rows.isArray()) throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Missing statement lines");
        for (var row : rows) {
            String key=SandboxChannels.requireText(row,"partyType")+"|"+SandboxChannels.requireText(row,"merchantId");
            BigDecimal amount;
            try { amount=new BigDecimal(row.path(amountField).asText()).setScale(2,java.math.RoundingMode.UNNECESSARY); }
            catch (IllegalArgumentException | ArithmeticException invalid) {
                throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid statement amount");
            }
            if (amount.signum()<0 || result.putIfAbsent(key,amount)!=null)
                throw new BizException(ErrorCode.THIRD_PARTY_UNAVAILABLE,"Invalid statement line");
        }
        return result;
    }

    private static List<ProfitShareReceiver> flowsForRefund(Map<String,BigDecimal> original,Map<String,BigDecimal> amounts) {
        var rows=new ArrayList<ProfitShareReceiver>();
        for (var line:original.entrySet()) {
            String[] parts=line.getKey().split("\\|",2);
            var amount=amounts.getOrDefault(parts[0],BigDecimal.ZERO);
            if (amount.signum()>0) {
                if (amount.compareTo(line.getValue())>0)
                    throw new BizException(ErrorCode.INVALID_STATE_TRANSITION,"Return exceeds original share");
                rows.add(new ProfitShareReceiver(parts[0],parts[1],amount.toPlainString()));
            }
        }
        return rows;
    }

    private static Map<String,BigDecimal> canonical(List<ProfitShareReceiver> rows) {
        var map=new TreeMap<String,BigDecimal>();
        for (var row : rows) map.put(row.getPartyType()+"|"+row.getMerchantId(),
                new BigDecimal(row.getAmount()).setScale(2));
        return map;
    }
}
