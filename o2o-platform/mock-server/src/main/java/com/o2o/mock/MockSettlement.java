package com.o2o.mock;

import com.o2o.common.*;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class MockSettlement {
    private final List<Map<String,Object>> rows = new ArrayList<>();
    private final Map<String,Map<String,Object>> executions = new HashMap<>();
    private final Map<String,String> reversals = new HashMap<>();

    public MockSettlement() {
        settle("O202612220000903","1001","29.90","2026-12-22 10:45:00");
        settle("O202612220000905","1001","29.90","2026-12-22 11:10:00");
    }

    public synchronized void settle(String order,String warehouse,String paid,String at) {
        if (rows.stream().anyMatch(r -> order.equals(r.get("orderNo")))) return;
        var amounts=SettlementMath.allocate(new BigDecimal(paid),SettlementMath.STANDARD);
        for (String party : SettlementMath.PARTIES) {
            String id=switch(party) {case "WAREHOUSE" -> "WH-"+warehouse; case "MARKET" -> "MKT-001"; default -> "HQ-001";};
            String amount=amounts.get(party).toPlainString();
            rows.add(0,new LinkedHashMap<>(Map.of("orderNo",order,"partyType",party,"partyId",id,
                    "ratio",SettlementMath.STANDARD.get(party),"amount",amount,"rollbackedAmount","0.00",
                    "netAmount",amount,"status","LEDGERED","period",at.substring(0,7),"createdAt",at)));
        }
    }

    public synchronized void reverse(String order,String number,String refund) {
        var lines=rows.stream().filter(r -> order.equals(r.get("orderNo"))).toList();
        if (lines.isEmpty()) return;
        var gross=new HashMap<String,BigDecimal>();
        for (var r:lines) gross.put((String)r.get("partyType"),money(r,"amount"));
        var reversed=SettlementMath.reverse(new BigDecimal(refund),SettlementMath.STANDARD,gross);
        for (var r:lines) {
            var amount=reversed.get(r.get("partyType"));
            var net=money(r,"amount").subtract(amount);
            r.put("rollbackedAmount",amount.toPlainString());
            r.put("netAmount",net.toPlainString());
            if (net.signum()==0) r.put("status","ROLLBACKED");
        }
        reversals.put(order+"/"+number,"RB-"+UUID.randomUUID());
    }

    public synchronized Map<String,Object> execute(String order, Map<String,Object> sample) {
        if (executions.containsKey(order)) return executions.get(order);
        var lines = rows.stream().filter(r -> order.equals(r.get("orderNo"))).toList();
        if (lines.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        if (!"O202612220000903".equals(order)) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION);
        var receivers = new ArrayList<Map<String,String>>();
        for (String party : List.of("WAREHOUSE","MARKET")) {
            var row=lines.stream().filter(r -> party.equals(r.get("partyType"))).findFirst().orElseThrow();
            receivers.add(Map.of("partyType",party,"merchantId","MCH-"+row.get("partyId"),"amount",row.get("netAmount").toString()));
        }
        sample.put("orderNo",order);
        sample.put("receivers",receivers);
        executions.put(order,sample);
        return sample;
    }

    public synchronized void verify(String order,String id,List<String> parts) {
        var execution = executions.get(order);
        if (execution==null || !id.equals(execution.get("shareNo"))) throw new BizException(ErrorCode.NOT_FOUND);
        if (parts.isEmpty()) return;
        var expected = new ArrayList<String>();
        for (Object item : (List<?>) execution.get("receivers")) {
            var row=(Map<?,?>)item;
            expected.add(row.get("partyType")+"|"+row.get("merchantId")+"|"+row.get("amount"));
        }
        for (String part : parts) if (!expected.remove(part)) throw new BizException(ErrorCode.INVALID_PARAMETER);
        if (!expected.isEmpty()) throw new BizException(ErrorCode.INVALID_PARAMETER);
    }

    public synchronized Map<String,Object> reconcile(String order) {
        var execution=executions.get(order);
        if (execution==null) throw new BizException(ErrorCode.NOT_FOUND);
        return Map.of("orderNo",order,"shareNo",execution.get("shareNo"),"status","BALANCED");
    }

    public synchronized String rollback(String order,String refund) {
        String id=reversals.get(order+"/"+refund);
        if (id==null) throw new BizException(ErrorCode.INVALID_STATE_TRANSITION);
        return id;
    }

    private static BigDecimal money(Map<String,Object> row,String key) {
        return new BigDecimal(row.get(key).toString());
    }
    private static String sum(List<Map<String,Object>> group,String key) {
        return group.stream().map(r -> money(r,key)).reduce(new BigDecimal("0.00"),BigDecimal::add).toPlainString();
    }
    private static long count(List<Map<String,Object>> group) {
        return group.stream().map(r -> r.get("orderNo")).distinct().count();
    }
    private static Map<String,Object> page(List<Map<String,Object>> list,int page,int size) {
        if(page<1 || size<1 || size>100) throw new BizException(ErrorCode.INVALID_PARAMETER);
        return Map.of("total",list.size(),"list",list.stream().skip((long)(page-1)*size).limit(size).map(Map::copyOf).toList());
    }
    private List<Map<String,Object>> filter(Map<String,String> query) {
        return rows.stream().filter(r -> List.of("partyType","partyId","period","status").stream()
                .allMatch(k -> query.getOrDefault(k,"").isBlank() || query.get(k).equals(r.get(k))))
                .filter(r -> r.get("period").toString().compareTo(query.getOrDefault("periodStart",""))>=0)
                .filter(r -> query.getOrDefault("periodEnd","").isBlank() ||
                        r.get("period").toString().compareTo(query.get("periodEnd"))<=0).toList();
    }

    public synchronized Map<String,Object> ledger(Map<String,String> query,int page,int size) {
        return page(filter(query),page,size);
    }
    private static Map<String,Object> totals(List<Map<String,Object>> group) {
        var row=new LinkedHashMap<String,Object>();
        row.put("count",group.size());
        row.put("amount",sum(group,"amount"));
        row.put("ledgeredAmount",sum(group,"netAmount"));
        row.put("rollbackedAmount",sum(group,"rollbackedAmount"));
        return row;
    }
    public synchronized Map<String,Object> summary(Map<String,String> query) {
        var group=filter(query);
        var out=totals(group);
        out.put("totalCount",out.remove("count"));
        out.put("totalAmount",out.remove("amount"));
        out.put("netAmount",out.get("ledgeredAmount"));
        out.put("orderCount",count(group));
        var parties=new ArrayList<Map<String,Object>>();
        for (String party:SettlementMath.PARTIES) {
            var agg=totals(group.stream().filter(r -> party.equals(r.get("partyType"))).toList());
            agg.put("partyType",party);
            if(query.getOrDefault("partyType","").isBlank() || party.equals(query.get("partyType"))) parties.add(agg);
            out.put(party.toLowerCase(Locale.ROOT),agg.get("amount"));
        }
        out.put("byParty",parties);
        var periods=new ArrayList<Map<String,Object>>();
        group.stream().collect(Collectors.groupingBy(r -> r.get("period"))).forEach((k,v) -> {
            var agg=totals(v);
            agg.put("period",k);
            periods.add(agg);
        });
        out.put("byPeriod",periods);
        out.put("period",periods.size()==1 ? periods.get(0).get("period") : "ALL");
        out.put("reconciliation",Map.of("checkedOrders",count(rows),"mismatchCount",0,"issues",List.of()));
        return out;
    }

    public synchronized Map<String,Object> statements(Map<String,String> query,int number,int size) {
        var result=new ArrayList<Map<String,Object>>();
        filter(query).stream().collect(Collectors.groupingBy(r -> r.get("period")+"-"+r.get("partyId"))).forEach((k,v) -> {
            var line=totals(v);
            var first=v.get(0);
            for (String field:List.of("period","partyType","partyId")) line.put(field,first.get(field));
            line.put("statementNo","ST-"+k.replaceFirst("-",""));
            line.put("itemCount",line.remove("count"));
            line.put("orderCount",count(v));
            line.put("grossAmount",line.get("amount"));
            line.put("netAmount",line.get("ledgeredAmount"));
            line.put("amount",line.get("netAmount"));
            line.put("status",money(line,"rollbackedAmount").signum()>0 ? "ADJUSTED":"GENERATED");
            result.add(line);
        });
        result.sort(Comparator.comparing((Map<String,Object> r)->r.get("period").toString()).reversed()
                .thenComparingInt(r -> SettlementMath.PARTIES.indexOf(r.get("partyType"))));
        return page(result,number,size);
    }
}
