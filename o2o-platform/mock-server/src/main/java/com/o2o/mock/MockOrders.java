package com.o2o.mock;

import com.o2o.common.*;
import org.springframework.stereotype.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Component
public class MockOrders {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final MockData data;
    private final MockSettlement book;
    private final Map<String,String> beforeRefund = new HashMap<>();
    private final Map<String, Map<String,Object>> orders = new LinkedHashMap<>();
    private final Map<String,String> owners = new HashMap<>();
    private final Map<String,String> payments = new HashMap<>();

    private final Map<String,List<Map<String,Object>>> logs = new HashMap<>();
    private final Map<String,String> refundIds = new HashMap<>();
    private final Map<String,String> refundAmounts = new HashMap<>();

    private static String now() {
        return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).format(FORMAT);
    }

    private void change(Map<String,Object> row, String status) {
        if ("COMPLETED".equals(status)) book.settle(row.get("orderNo").toString(),
                row.getOrDefault("warehouseId","1001").toString(),row.get("payAmount").toString(),now());
        var entry = new LinkedHashMap<String,Object>();
        entry.put("fromStatus",row.put("status", status));
        entry.put("toStatus",status);
        entry.put("operator","MOCK");
        entry.put("remark",status);
        entry.put("createdAt",now());
        logs.computeIfAbsent(row.get("orderNo").toString(), id -> new ArrayList<>()).add(entry);
    }

    private void register(String id, Map<String,Object> row) {
        row.put("createdAt",now());
        row.remove("status");
        change(row,"PENDING_PAY");
        orders.put(id,row);
    }

    public synchronized Map<String,Object> history(String id) {
        find(id);
        var records = List.copyOf(logs.get(id));
        return Map.of("total",records.size(),"list",records);
    }

    private final DeliveryPolicy policy;
    private final Map<String,Long> dispatched = new HashMap<>();
    private final Map<String,Set<String>> escalations = new HashMap<>();

    public MockOrders(MockData data, DeliveryPolicy policy, MockSettlement book) {
        this.book=book;
        this.policy = policy;
        this.data = data;
        register(MockData.DEMO_ORDER_NO, data.orderDetail());
        String pending = "O202612220000905";
        var seed = data.orderDetail();
        seed.put("orderNo",pending);
        seed.put("status","REFUNDING");
        orders.put(pending,seed);
        owners.put(pending,"U202612220001");
        refundIds.put(pending,"R202612220000905");
        refundAmounts.put(pending,"29.90");
        beforeRefund.put(pending,"COMPLETED");
        payments.put(MockData.DEMO_ORDER_NO, "P202612221000000001");
    }

    public synchronized Map<String,Object> create(Map<String,Object> input) {
        String id = "O" + UUID.randomUUID().toString().replace("-", "");
        if (input.get("greetingCardId") instanceof String saved) {
            if (input.containsKey("greetingCard")) throw new BizException(ErrorCode.INVALID_PARAMETER);
            input = new LinkedHashMap<>(input);
            input.put("greetingCard",data.readCard(saved));
        }
        if (input.get("greetingCard") instanceof String text && text.isBlank())
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        var row = data.orderData();
        data.price(row,input,false);
        row.put("orderNo", id);
        row.put("snapshotId","SNAP-" + id);
        for (String key : List.of("warehouseId","address","items","greetingCard"))
            if (input.containsKey(key)) row.put(key, input.get(key));
        row.put("referrerId",data.referralCode(UserContext.userId()));
        owners.put(id, UserContext.userId());
        register(id, row);
        return summary(row);
    }

    private Map<String,Object> summary(Map<String,Object> row) {
        Map<String,Object> result = new LinkedHashMap<>();
        for (String key : List.of("orderNo","status","amount","deliveryFee","discount","payAmount",
                "payExpireAt","snapshotId","splitRatio")) result.put(key,row.get(key));
        return result;
    }

    public synchronized String refundAmount(String id) {
        return refundAmounts.get(id);
    }

    private boolean visible(String id) {
        return !owners.containsKey(id) || Objects.equals(owners.get(id), UserContext.userId());
    }

    private Map<String,Object> find(String id) {
        var row = orders.get(id);
        if (row == null) throw new BizException(ErrorCode.NOT_FOUND, "Unknown order");
        if ("PENDING_PAY".equals(row.get("status")) && LocalDateTime.now(ZoneId.of("Asia/Shanghai"))
                .isAfter(LocalDateTime.parse(row.get("payExpireAt").toString(), FORMAT))) change(row,"CANCELLED");
        return row;
    }

    public synchronized Map<String,Object> detail(String id) {
        if (!visible(id)) throw new BizException(ErrorCode.NOT_FOUND, "Unknown order");
        var detail = new LinkedHashMap<>(find(id));
        detail.put("statusText",switch (detail.get("status").toString()) {
            case "PENDING_PAY" -> "待支付";
            case "WAIT_ACCEPT" -> "待接单";
            case "PICKING" -> "拣货中";
            case "WAIT_PICKUP" -> "待取货";
            case "DELIVERING" -> "配送中";
            case "COMPLETED" -> "已完成";
            case "CANCELLED" -> "已取消";
            case "REFUNDING" -> "退款中";
            default -> "已退款";
        });
        detail.putIfAbsent("deliveryNo", null);
        detail.putIfAbsent("etaMinutes", null);
        detail.putIfAbsent("greetingCard", null);
        detail.putIfAbsent("referrerId", null);
        detail.putIfAbsent("cancelReason", null);
        var items = new ArrayList<Map<String,Object>>();
        for (Object raw : (List<?>) detail.get("items")) {
            var item = (Map<?,?>) raw;
            var sku = item.get("skuId").toString();
            var example = data.productDetail(sku.replace("SKU-","SPU-").replaceFirst("-[0-9]+$",""));
            var qty = (Integer) item.get("qty");
            var amount = new java.math.BigDecimal(example.get("price").toString()).multiply(java.math.BigDecimal.valueOf(qty));
            items.add(Map.of("skuId",sku,"qty",qty,"title",example.get("title"),"spuId",example.get("spuId"),
                    "price",example.get("price"),"amount",amount.toPlainString()));
        }
        detail.put("items",items);
        return detail;
    }

    public synchronized Map<String,Object> list(int page, int size, String status) {
        var rows = orders.keySet().stream().filter(this::visible).map(this::find).map(this::summary)
                .filter(row -> status == null || status.equals(row.get("status"))).toList();
        return Map.of("total", rows.size(), "list", rows.stream().skip((page-1L)*size).limit(size).toList());
    }

    public synchronized Map<String,Object> pay(String id) {
        if (!"PENDING_PAY".equals(detail(id).get("status")))
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "Order not payable");
        var result = data.payData();
        result.put("payNo", payments.computeIfAbsent(id, k -> "P" + UUID.randomUUID()));
        return result;
    }

    public synchronized void payment(String id, String payNo, String amount, boolean success) {
        var row = find(id);
        if (!payNo.equals(payments.get(id)) || !amount.equals(row.get("payAmount")))
            throw new BizException(ErrorCode.INVALID_PARAMETER, "Payment or amount mismatch");
        if (!"PENDING_PAY".equals(row.get("status")))
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "Order not payable");
        if (success) {
            change(row,"WAIT_ACCEPT");
            delivery(id);
        }
    }

    public synchronized void transition(String id, String target, String... allowed) {
        var row = detail(id);
        if (!Arrays.asList(allowed).contains(row.get("status")))
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "Invalid order transition");
        change(orders.get(id),target);
    }

    private final Map<String,String> deliveries = new HashMap<>();

    public synchronized Map<String,Object> delivery(String order) {
        if (!"WAIT_ACCEPT".equals(find(order).get("status")))
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "Order not ready for delivery");
        var result = data.delivery();
        String id = deliveries.entrySet().stream().filter(e -> order.equals(e.getValue()))
                .map(Map.Entry::getKey).findFirst().orElseGet(() ->
                        MockData.DEMO_ORDER_NO.equals(order) ? MockData.DEMO_DELIVERY_NO : "D" + UUID.randomUUID());
        if (escalations.getOrDefault(id, Set.of()).contains("SWITCH_PROVIDER")) {
            result.put("provider","PAOTUI-B");
            result.put("attempts",2);
        }
        result.put("deliveryNo",id);
        deliveries.put(id,order);
        dispatched.putIfAbsent(id, Instant.now().getEpochSecond());
        find(order).put("deliveryNo",id);
        find(order).put("etaMinutes",result.get("etaMinutes"));
        return result;
    }

    public synchronized Map<String,Object> escalate(String id, String action, String reason, String simulatedAge) {
        boolean auto = "AUTO_CHECK".equals(action);
        String expected = switch (action) {
            case "AUTO_CHECK" -> "SCHEDULED";
            case "VOICE_CALL" -> "WAREHOUSE_TIMEOUT";
            case "ADD_TIP","SWITCH_PROVIDER" -> "RIDER_TIMEOUT";
            default -> "";
        };
        if (!expected.equals(reason)) throw new BizException(ErrorCode.INVALID_PARAMETER);
        if (!deliveries.containsKey(id)) throw new BizException(ErrorCode.NOT_FOUND);
        var done = escalations.computeIfAbsent(id, ignored -> new HashSet<>());
        String state = find(deliveries.get(id)).get("status").toString();
        boolean active = Set.of("WAIT_ACCEPT","PICKING","WAIT_PICKUP","DELIVERING").contains(state);
        if (!auto) {
            if (!active || ("SWITCH_PROVIDER".equals(action) && done.contains(action)))
                throw new BizException(ErrorCode.INVALID_STATE_TRANSITION);
            done.add(action);
            return Map.of("deliveryNo",id,"action",action,"executed",true);
        }
        long age = Instant.now().getEpochSecond() - dispatched.get(id);
        if (simulatedAge != null) {
            try { age = Long.parseLong(simulatedAge); }
            catch (NumberFormatException e) { throw new BizException(ErrorCode.INVALID_PARAMETER); }
            if (age < 0) throw new BizException(ErrorCode.INVALID_PARAMETER);
        }
        List<String> actions = active ? policy.due(age,"WAIT_ACCEPT".equals(state),
                !done.contains("SWITCH_PROVIDER"),done) : List.of();
        done.addAll(actions);
        return Map.of("deliveryNo",id,"action",action,"executed",!actions.isEmpty(),"actions",actions);
    }

    private final Map<String,List<Map<String,Object>>> tracks = new HashMap<>();

    public synchronized Map<String,Object> track(String id) {
        String order = deliveries.get(id);
        if (order==null && MockData.DEMO_DELIVERY_NO.equals(id)) order=MockData.DEMO_ORDER_NO;
        if (order==null) throw new BizException(ErrorCode.NOT_FOUND);
        var row=detail(order);
        String state=row.get("status").toString();
        var points=tracks.getOrDefault(id,List.of());
        String status=switch(state) {
            case "PENDING_PAY" -> "WAIT_ACCEPT";
            case "PICKING" -> "ACCEPTED";
            case "WAIT_PICKUP" -> "PICKED";
            case "COMPLETED" -> "SIGNED";
            default -> state;
        };
        long eta=dispatched.getOrDefault(id,Instant.now().getEpochSecond())+1800;
        long remaining=Set.of("SIGNED","CANCELLED").contains(status) ? 0 : Math.max(0,eta-Instant.now().getEpochSecond());
        var response=new LinkedHashMap<String,Object>();
        var rider=new LinkedHashMap<String,Object>();
        rider.put("name",null);
        rider.put("phoneMasked",null);
        response.put("rider",rider);
        response.put("deliveryNo",id);
        response.put("status",status);
        response.put("track",List.copyOf(points));
        var last=points.isEmpty() ? null : points.get(points.size()-1);
        response.put("currentLocation",last==null ? null : Map.of("lng",last.get("lng"),"lat",last.get("lat")));
        response.put("remainMinutes",(remaining+59)/60);
        response.put("remainSeconds",remaining);
        response.put("etaAt",LocalDateTime.ofInstant(Instant.ofEpochSecond(eta),ZoneId.of("Asia/Shanghai")).format(FORMAT));
        return response;
    }

    public synchronized void deliver(String id, String status, String at, String lng, String lat) {
        if (!deliveries.containsKey(id)) throw new BizException(ErrorCode.NOT_FOUND, "Unknown delivery");
        var row = find(deliveries.get(id));
        String expected = switch (status) {
            case "ACCEPTED" -> "WAIT_ACCEPT";
            case "PICKED" -> "PICKING";
            case "DELIVERING" -> "WAIT_PICKUP";
            case "SIGNED" -> "DELIVERING";
            default -> "";
        };
        if ("CANCELLED".equals(status)) {
            deliveries.remove(id);
            return;
        }
        if ("SIGNED".equals(status) && "COMPLETED".equals(row.get("status"))) return;
        boolean update="DELIVERING".equals(status) && status.equals(row.get("status")) && !lng.isEmpty();
        if (!update && !expected.equals(row.get("status")))
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "Invalid delivery transition");
        if (!lng.isEmpty()) {
            var point=new DeliveryPoint(Double.parseDouble(lng),Double.parseDouble(lat));
            var points=tracks.computeIfAbsent(id,key -> new ArrayList<>());
            points.add(Map.of("lng",point.lng(),"lat",point.lat(),"at",at.isBlank()?now():at));
            points.sort(Comparator.comparing(p -> p.get("at").toString()));
            if (points.size()>200) points.remove(0);
        }
        if (update) return;
        change(row, switch (status) {
            case "ACCEPTED" -> "PICKING";
            case "PICKED" -> "WAIT_PICKUP";
            case "DELIVERING" -> "DELIVERING";
            default -> "COMPLETED";
        });
    }

    public synchronized String requestRefund(String id, Object amount) {
        String value = amount == null ? detail(id).get("payAmount").toString() : amount.toString();
        if (!value.matches("[0-9]{1,8}[.][0-9]{2}") || new java.math.BigDecimal(value).signum() <= 0 ||
                new java.math.BigDecimal(value).compareTo(new java.math.BigDecimal(detail(id).get("payAmount").toString())) > 0)
            throw new BizException(ErrorCode.INVALID_PARAMETER, "Invalid refund amount");
        beforeRefund.put(id,detail(id).get("status").toString());
        transition(id,"REFUNDING","WAIT_ACCEPT","PICKING","WAIT_PICKUP","DELIVERING","COMPLETED");
        String number = MockData.DEMO_ORDER_NO.equals(id) ? "R20261222001" : "R" + UUID.randomUUID();
        refundIds.put(id,number);
        refundAmounts.put(id,value);
        return number;
    }

    public synchronized String refund(String id, String number, String amount, boolean success) {
        if (!number.equals(refundIds.get(id)) || !amount.equals(refundAmounts.get(id)))
            throw new BizException(ErrorCode.INVALID_PARAMETER, "Refund or amount mismatch");
        var row = find(id);
        if (!"REFUNDING".equals(row.get("status")))
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION, "No refund pending");
        if (success) {
            book.reverse(id,number,amount);
            change(row,"REFUNDED");
        } else change(row,beforeRefund.get(id));
        return row.get("status").toString();
    }
}
