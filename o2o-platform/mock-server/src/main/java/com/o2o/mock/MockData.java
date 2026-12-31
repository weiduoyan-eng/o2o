package com.o2o.mock;

import com.o2o.common.BizException;
import com.o2o.common.DeliveryPoint;
import com.o2o.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mock 样例数据，与 infra/sql/schema.sql 初始化数据及 openapi.yaml schema 对齐
 */
@Component
public class MockData {
    private final com.o2o.common.ApiContract contract;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper;

    public MockData(com.o2o.common.ApiContract contract, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        this.contract = contract;
        this.mapper = mapper;
    }

    /** Fresh copies for static demonstration data. Never mutate the shared contract. */
    public Map<String,Object> example(String operation, Object... overrides) {
        Map<String,Object> result = mapper.convertValue(contract.example(operation),
                new com.fasterxml.jackson.core.type.TypeReference<Map<String,Object>>() {});
        result.putAll(map(overrides));
        return result;
    }

    public Map<String,Object> writeExample(String operation, Map<String,Object> input, Object... overrides) {
        var result = example(operation);
        for (var entry : input.entrySet()) {
            if (result.containsKey(entry.getKey())) result.put(entry.getKey(),entry.getValue());
        }
        result.putAll(map(overrides));
        return result;
    }


    public static final String DEMO_ORDER_NO = "O202612221000000001";
    public static final String DEMO_DELIVERY_NO = "D202612221000000001";
    public static final String DEMO_USER_ID = "U10001";
    public static final String NOW = "2026-12-22 10:00:00";

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    // ---------------- 鉴权与归因 ----------------

    public Map<String, Object> loginData() {
        return map(
                "token", "mock-jwt-token-use-X-Mock-Token-header-or-call-wx-login",
                "expiresIn", 7200,
                "userId", DEMO_USER_ID,
                "isNewUser", false
        );
    }

    public Map<String, Object> userProfile() {
        return map(
                "userId", DEMO_USER_ID,
                "nickname", "演示用户",
                "openidMasked", "oXxxx***Masked",
                "referrerId", null,
                "bindTime", null
        );
    }

    private record Referral(String code,String time) {}
    private final Map<String,Referral> referrals = new java.util.concurrent.ConcurrentHashMap<>();

    public Map<String,Object> bindReferral(String user,String input) {
        var code=com.o2o.common.ReferralCode.normalize(input);
        var candidate=new Referral(code,java.time.LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        var existing=referrals.putIfAbsent(user,candidate);
        var result=existing==null ? candidate : existing;
        return map("bound",true,"referrerId",result.code,"bindTime",result.time,"firstBind",existing==null);
    }

    public void populateReferral(String user,Map<String,Object> result) {
        var bound=referrals.get(user);
        result.put("referrerId",bound==null ? null : bound.code);
        result.put("bindTime",bound==null ? null : bound.time);
    }

    public String referralCode(String user) {
        var bound=referrals.get(user);
        return bound==null ? null : bound.code;
    }

    public Map<String, Object> poster() {
        return map(
                "posterUrl", "https://cdn.example.com/poster/REF-SOUTH-001.png",
                "qrScene", "REF-SOUTH-001",
                "expireIn", 1800
        );
    }

    // ---------------- 位置与选仓 ----------------


    public Map<String, Object> routeData() {
        return map(
                "warehouseId", "1001",
                "warehouseName", "南山科技园前置仓",
                "distanceKm", 1.2,
                "etaMinutes", 30,
                "etaText", "下单立即30分钟送达",
                "supportedSkus", List.of("SKU-1001-01", "SKU-1002-01", "SKU-1003-01"),
                "deliveryFee", "0.00",
                "freeDeliveryThreshold", "29.00"
        );
    }


    public Map<String, Object> fences() {
        return map(
                "total", 3,
                "list", List.of(fence("2001", "1001", "南山区"),
                        fence("2002", "1002", "福田区"),
                        fence("2003", "1003", "罗湖区"))
        );
    }

    private Map<String, Object> fence(String id, String warehouseId, String district) {
        return map(
                "id", id,
                "warehouseId", warehouseId,
                "district", district,
                "polygon", List.of(
                        List.of(113.93, 22.55), List.of(113.97, 22.55),
                        List.of(113.97, 22.52), List.of(113.93, 22.52)
                ),
                "enabled", true,
                "version", 1
        );
    }

    // ---------------- 商品与营销 ----------------

    public List<Map<String, Object>> banners() {
        return List.of(
                map("id", "6001", "title", "30分钟极速达 · 首单立减10元",
                        "imageUrl", "https://cdn.example.com/banner/top-1.jpg", "link", "/pages/index/index"),
                map("id", "6002", "title", "水果礼盒买一送一",
                        "imageUrl", "https://cdn.example.com/banner/top-2.jpg", "link", "/pages/product/detail?id=SPU-1001")
        );
    }

    public Map<String, Object> products() {
        var list = catalog();
        return map("total", list.size(), "list", list);
    }

    public Map<String,Object> storefront(int page,int size,String keyword,String category,String warehouse,
                                          java.math.BigDecimal min,java.math.BigDecimal max) {
        if (min!=null && max!=null && min.compareTo(max)>0)
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        if (warehouse!=null && !warehouse.isBlank() && !warehouse.matches("[0-9]+"))
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        var rows = catalog().stream().filter(row -> {
            String id=row.get("spuId").toString();
            var price=new java.math.BigDecimal(row.get("price").toString());
            String term=keyword==null ? "" : keyword.strip().toLowerCase(java.util.Locale.ROOT);
            return (warehouse==null || warehouse.isBlank() || stocked(warehouse,id))
                    && (category==null || category.isBlank() || category.equals(switch(id) {
                        case "SPU-1001" -> "CAT-FRUIT";
                        case "SPU-1002" -> "CAT-DRINK";
                        case "SPU-1003" -> "CAT-FRESH";
                        case "SPU-1004" -> "CAT-CAKE";
                        case "SPU-1005" -> "CAT-SNACK";
                        default -> "CAT-FLOWER";
                    }))
                    && (min==null || price.compareTo(min)>=0) && (max==null || price.compareTo(max)<=0)
                    && List.of("title","spuId","shelfCode").stream().anyMatch(key ->
                        row.get(key).toString().toLowerCase(java.util.Locale.ROOT).contains(term));
        }).toList();
        return map("total",rows.size(),"list",rows.stream().skip((long)(page-1)*size).limit(size).toList());
    }

    private static boolean stocked(String warehouse,String product) {
        return "1001".equals(warehouse) || ("1002".equals(warehouse) && List.of("SPU-1001","SPU-1003").contains(product));
    }

    public Map<String,Object> storefrontRoute(double lng,double lat,String requested) {
        if (requested!=null && java.util.Arrays.stream(requested.split(",")).allMatch(String::isBlank))
            throw new BizException(ErrorCode.INVALID_PARAMETER);
        var point=new DeliveryPoint(lng,lat);
        var area=AREAS.stream().filter(a -> point.lng()>=a.west && point.lng()<a.east
                && point.lat()>=a.south && point.lat()<a.north && point.distanceKm(a.lng,a.lat)<=a.radius)
                .findFirst().orElseThrow(() -> new BizException(ErrorCode.NO_AVAILABLE_WAREHOUSE));
        var skus=catalog().stream().map(r -> r.get("spuId").toString()).filter(id -> stocked(area.id,id))
                .map(id -> id.replace("SPU-","SKU-")+"-01").toList();
        if (requested!=null && !java.util.Arrays.stream(requested.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).allMatch(skus::contains))
            throw new BizException(ErrorCode.NO_AVAILABLE_WAREHOUSE);
        var result=routeData();
        result.put("warehouseId",area.id);
        result.put("warehouseName",area.name);
        result.put("supportedSkus",skus);
        return result;
    }

    private List<Map<String,Object>> catalog() {
        return List.of(
                product("SPU-1001", "夏日清凉水果礼盒", "29.90", "39.90", "A-01", true, "AVAILABLE"),
                product("SPU-1002", "现磨精品咖啡套装", "68.00", "88.00", "A-02", true, "AVAILABLE"),
                product("SPU-1003", "有机蔬菜净菜包", "19.90", "25.90", "B-01", false, "AVAILABLE"),
                product("SPU-1004", "网红草莓慕斯蛋糕", "128.00", "168.00", "C-01", false, "LOW"),
                product("SPU-1005", "进口零食大礼包", "88.00", "108.00", "C-02", true, "AVAILABLE"),
                product("SPU-1006", "鲜花速递 · 浪漫玫瑰", "218.00", "268.00", "D-01", false, "AVAILABLE")
        );
    }

    private Map<String, Object> product(String spuId, String title, String price, String originalPrice,
                                        String shelfCode, boolean bundle, String stockStatus) {
        return map(
                "spuId", spuId,
                "title", title,
                "price", price,
                "originalPrice", originalPrice,
                "coverUrl", "https://cdn.example.com/products/" + spuId + ".jpg",
                "shelfCode", shelfCode,
                "isBundle", bundle,
                "stockStatus", stockStatus
        );
    }

    private record Card(String owner,String content) {}
    private final Map<String,Card> cards = new java.util.concurrent.ConcurrentHashMap<>();

    public String saveCard(String content) {
        String id=java.util.UUID.randomUUID().toString();
        cards.put(id,new Card(com.o2o.common.UserContext.userId(),content));
        return id;
    }

    public String readCard(String id) {
        Card card=cards.get(id);
        if (card==null || !card.owner.equals(com.o2o.common.UserContext.userId()))
            throw new BizException(ErrorCode.NOT_FOUND);
        return card.content;
    }

    public Map<String, Object> productDetail(String id) {
        var detail = catalog().stream().filter(item -> id.equals(item.get("spuId"))).findFirst()
                .orElseGet(() -> product(id, "夏日清凉水果礼盒", "29.90", "39.90", "A-01", true, "AVAILABLE"));
        String product = detail.get("spuId").toString();
        List<Map<String,Object>> components = switch (product) {
            case "SPU-1001" -> List.of(map("name","麒麟西瓜","qty",1,"imageUrl","https://cdn.example.com/p/watermelon.jpg"),
                    map("name","阳光玫瑰葡萄","qty",1,"imageUrl","https://cdn.example.com/p/grape.jpg"));
            case "SPU-1002" -> List.of(map("name","精品咖啡豆250g","qty",1,"imageUrl",null),
                    map("name","挂耳咖啡5片","qty",1,"imageUrl",null),map("name","手冲壶","qty",1,"imageUrl",null));
            case "SPU-1005" -> List.of(map("name","巧克力","qty",2,"imageUrl",null),map("name","坚果","qty",3,"imageUrl",null));
            default -> List.of();
        };
        detail.put("bundleItems",components);
        detail.put("supportGreetingCard",!List.of("SPU-1003","SPU-1005").contains(product));
        detail.put("greetingCardLimit",20);
        return detail;
    }

    private record Inventory(int available, int version) {}
    private final Map<String,Inventory> inventory = new java.util.HashMap<>();

    public synchronized Map<String,Object> stock(String id, String warehouse) {
        String sku = id.startsWith("SKU-") ? id : id.replace("SPU-","SKU-")+"-01";
        var row = inventory.getOrDefault(warehouse+"/"+sku,new Inventory(50,0));
        return map("warehouseId",warehouse,"skuId",sku,"available",row.available(),"locked",0,"version",row.version());
    }

    public synchronized void adjustStock(String product, Map<?,?> adjustment) {
        String sku=adjustment.get("skuId").toString();
        String warehouse=adjustment.get("warehouseId").toString();
        int delta=((Number)adjustment.get("delta")).intValue();
        int expected=((Number)adjustment.get("expectedVersion")).intValue();
        if (delta==0) throw new BizException(ErrorCode.INVALID_PARAMETER);
        var row=inventory.getOrDefault(warehouse+"/"+sku,new Inventory(50,0));
        long next=(long)row.available()+delta;
        if (!sku.startsWith(product.replace("SPU-","SKU-")+"-") || expected!=row.version() || next<0 || next>Integer.MAX_VALUE)
            throw new BizException(ErrorCode.INVALID_STATE_TRANSITION);
        inventory.put(warehouse+"/"+sku,new Inventory((int)next,row.version()+1));
    }


    public Map<String,Object> cart(Object items) { return cart(items,null); }

    public Map<String,Object> cart(Object items,String warehouse) {
        java.math.BigDecimal amount = new java.math.BigDecimal("0.00");
        var used = new java.util.HashSet<String>();
        for (Object raw : (List<?>)items) {
            var item = (Map<?,?>)raw;
            String sku = item.get("skuId").toString();
            String spu = sku.replace("SKU-","SPU-").replaceFirst("-[0-9]+$","");
            var product = catalog().stream().filter(row -> spu.equals(row.get("spuId"))).findFirst()
                    .orElseThrow(() -> new com.o2o.common.BizException(com.o2o.common.ErrorCode.INVALID_PARAMETER,"Unknown SKU"));
            used.add(spu);
            var unit = new java.math.BigDecimal(product.get("price").toString());
            amount = amount.add(unit.multiply(new java.math.BigDecimal(item.get("qty").toString())));
        }
        var threshold = new java.math.BigDecimal("29.00");
        boolean free = amount.compareTo(threshold) >= 0;
        var amountForSort=amount;
        return map("currentAmount",amount.toPlainString(),"threshold","29.00",
                "gapAmount",free ? "0.00" : threshold.subtract(amount).toPlainString(),
                "freeDelivery",free,"suggestions",free ? List.of() : catalog().stream()
                        .filter(p -> !used.contains(p.get("spuId")))
                        .filter(p -> warehouse==null || stocked(warehouse,p.get("spuId").toString()))
                        .sorted(java.util.Comparator.comparing(p -> new java.math.BigDecimal(p.get("price").toString())
                                .subtract(threshold.subtract(amountForSort)).abs()))
                        .limit(3).toList());
    }

    // Mirror the two online seed warehouses. The mock does not read the live warehouse table.
    private record Area(String id, String name, double lng, double lat, double radius,
                        double west, double east, double south, double north) {}
    private static final List<Area> AREAS = List.of(
            new Area("1001", "南山科技园前置仓", 113.95, 22.54, 3, 113.93, 113.97, 22.52, 22.55),
            new Area("1002", "福田中心前置仓", 114.06, 22.55, 3.5, 114.04, 114.08, 22.53, 22.57));

    public void price(Map<String,Object> row, Map<String,Object> input, boolean preview) {
        DeliveryPoint point = preview
                ? new DeliveryPoint(((Number)input.get("lng")).doubleValue(), ((Number)input.get("lat")).doubleValue())
                : DeliveryPoint.fromAddress((Map<?, ?>)input.get("address"));
        Area area = AREAS.stream()
                .filter(a -> preview || a.id.equals(input.get("warehouseId")))
                .filter(a -> point == null || (point.lng() >= a.west && point.lng() < a.east
                        && point.lat() >= a.south && point.lat() < a.north
                        && point.distanceKm(a.lng, a.lat) <= a.radius))
                .findFirst().orElseThrow(() -> new BizException(ErrorCode.NO_AVAILABLE_WAREHOUSE));
        double distance = point == null ? 0 : point.distanceKm(area.lng, area.lat);
        if (preview) {
            row.put("warehouseId", area.id);
            row.put("warehouseName", area.name);
        }
        var amount = cart(input.get("items")).get("currentAmount").toString();
        var fee = DeliveryPoint.fee(new java.math.BigDecimal(amount), distance).toPlainString();
        row.put("amount",amount);
        row.put("deliveryFee",fee);
        row.put("payAmount",new java.math.BigDecimal(amount).add(new java.math.BigDecimal(fee)).toPlainString());
    }

    // ---------------- 交易核心 ----------------

    public Map<String, Object> precheck() {
        return map(
                "pass", true,
                "warehouseId", "1001",
                "warehouseName", "南山科技园前置仓",
                "etaText", "下单立即30分钟送达",
                "deliveryFee", "0.00",
                "discount", "0.00",
                "payAmount", "29.90",
                "amount", "29.90"
        );
    }

    public Map<String, Object> orderData() {
        return map(
                "orderNo", DEMO_ORDER_NO,
                "status", "PENDING_PAY",
                "amount", "29.90",
                "deliveryFee", "0.00",
                "discount", "0.00",
                "payAmount", "29.90",
                "payExpireAt", java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).plusMinutes(10).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                "snapshotId", "SNAP-20261222001",
                "splitRatio", map("warehouse", 0.2, "market", 0.05, "hq", 0.75)
        );
    }


    public Map<String, Object> orderDetail() {
        Map<String, Object> detail = new LinkedHashMap<>(orderData());
        detail.put("warehouseId", "1001");
        detail.put("address", map("receiver", "张先生", "phone", "138****8888",
                "detail", "深圳市南山区科技园南区 A1 栋 1001"));
        detail.put("items", List.of(map("skuId", "SKU-1001-01", "title", "夏日清凉水果礼盒",
                "qty", 1, "unitPrice", "29.90")));
        detail.put("createdAt", NOW);
        return detail;
    }

    public Map<String, Object> payData() {
        return map(
                "payNo", "P202612221000000001",
                "paymentParams", map(
                        "appId", "wx-app-mock-0001",
                        "timeStamp", "1766373600",
                        "nonceStr", "mockNonceStr1234",
                        "package", "prepay_id=mock_prepay_20261222",
                        "signType", "RSA",
                        "paySign", "mockPaySignPlaceholder"
                )
        );
    }

    // ---------------- 履约配送 ----------------

    public Map<String, Object> delivery() {
        return map(
                "deliveryNo", DEMO_DELIVERY_NO,
                "provider", "PAOTUI-A", "attempts", 1, "switched", false,
                "status", "WAIT_ACCEPT",
                "etaMinutes", 30,
                "fee", "5.00"
        );
    }

    public Map<String, Object> trackData() {
        return map(
                "deliveryNo", DEMO_DELIVERY_NO,
                "status", "DELIVERING",
                "rider", map("name", "李骑手", "phoneMasked", "138****5678"),
                "currentLocation", map("lng", 113.956, "lat", 22.543),
                "remainMinutes", 12,
                "etaAt", "2026-12-22 10:30:00",
                "track", List.of(
                        map("lng", 113.950, "lat", 22.540, "at", "2026-12-22 10:05:00"),
                        map("lng", 113.953, "lat", 22.541, "at", "2026-12-22 10:10:00"),
                        map("lng", 113.956, "lat", 22.543, "at", "2026-12-22 10:15:00")
                )
        );
    }

}
