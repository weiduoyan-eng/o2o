-- Local/demo fixture only. Run once after schema.sql on a freshly initialized test database.
USE o2o_platform;
START TRANSACTION;

-- ============================================================
-- 初始化数据（与 Mock Server 样例数据保持一致）
-- ============================================================

INSERT INTO t_warehouse (id, name, owner_id, status, audit_result, lng, lat, radius, business_hours, phone, address) VALUES
(1001, '南山科技园前置仓', 'W-001', 'ONLINE', 'PASS', 113.9500000, 22.5400000, 3000, '09:00-22:00', '138****0001', '深圳市南山区科技园南区 A1'),
(1002, '福田中心前置仓', 'W-002', 'ONLINE', 'PASS', 114.0600000, 22.5500000, 3500, '08:30-23:00', '138****0002', '深圳市福田区中心三路 B2'),
(1003, '罗湖东门前置仓', 'W-003', 'BUSY',  'PASS', 114.1300000, 22.5480000, 2800, '10:00-21:30', '138****0003', '深圳市罗湖区东门中路 C3');

INSERT INTO t_fence (id, warehouse_id, district, polygon_json, version, enabled) VALUES
(2001, 1001, '南山区', '[[113.93,22.55],[113.97,22.55],[113.97,22.52],[113.93,22.52]]', 1, 1),
(2002, 1002, '福田区', '[[114.04,22.57],[114.08,22.57],[114.08,22.53],[114.04,22.53]]', 1, 1),
(2003, 1003, '罗湖区', '[[114.11,22.56],[114.15,22.56],[114.15,22.53],[114.11,22.53]]', 1, 1);

INSERT INTO t_product (id, spu_id, title, subtitle, price, original_price, cover_url, shelf_code, category_id, is_bundle, bundle_json, support_greeting_card, greeting_card_limit, status, sort_no) VALUES
(3001, 'SPU-1001', '夏日清凉水果礼盒', '精选时令鲜果 · 30分钟极速达', 29.90, 39.90, 'https://cdn.example.com/products/fruit-gift.jpg', 'A-01', 'CAT-FRUIT', 1, '[{"name":"麒麟西瓜","qty":1,"imageUrl":"https://cdn.example.com/p/watermelon.jpg"},{"name":"阳光玫瑰葡萄","qty":1,"imageUrl":"https://cdn.example.com/p/grape.jpg"}]', 1, 20, 'ON_SALE', 10),
(3002, 'SPU-1002', '现磨精品咖啡套装', '咖啡豆 + 挂耳 + 手冲壶', 68.00, 88.00, 'https://cdn.example.com/products/coffee-set.jpg', 'A-02', 'CAT-DRINK', 1, '[{"name":"精品咖啡豆250g","qty":1},{"name":"挂耳咖啡5片","qty":1},{"name":"手冲壶","qty":1}]', 1, 20, 'ON_SALE', 9),
(3003, 'SPU-1003', '有机蔬菜净菜包', '免洗免切 · 开袋即烹', 19.90, 25.90, 'https://cdn.example.com/products/veggie.jpg', 'B-01', 'CAT-FRESH', 0, NULL, 0, 20, 'ON_SALE', 8),
(3004, 'SPU-1004', '网红草莓慕斯蛋糕', '6寸 · 生日祝福可写贺卡', 128.00, 168.00, 'https://cdn.example.com/products/cake.jpg', 'C-01', 'CAT-CAKE', 0, NULL, 1, 20, 'ON_SALE', 7),
(3005, 'SPU-1005', '进口零食大礼包', '12款全球精选零食', 88.00, 108.00, 'https://cdn.example.com/products/snack.jpg', 'C-02', 'CAT-SNACK', 1, '[{"name":"巧克力","qty":2},{"name":"坚果","qty":3}]', 1, 20, 'ON_SALE', 6),
(3006, 'SPU-1006', '鲜花速递 · 浪漫玫瑰', '11枝红玫瑰 · 同城30分钟达', 218.00, 268.00, 'https://cdn.example.com/products/flower.jpg', 'D-01', 'CAT-FLOWER', 0, NULL, 1, 20, 'ON_SALE', 5);

INSERT INTO t_sku (id, sku_id, spu_id, spec_json, price, status) VALUES
(4001, 'SKU-1001-01', 'SPU-1001', '{"spec":"standard"}', 29.90, 'ON_SALE'),
(4002, 'SKU-1002-01', 'SPU-1002', '{"spec":"standard"}', 68.00, 'ON_SALE'),
(4003, 'SKU-1003-01', 'SPU-1003', '{"spec":"standard"}', 19.90, 'ON_SALE'),
(4004, 'SKU-1004-01', 'SPU-1004', '{"spec":"6寸"}', 128.00, 'ON_SALE'),
(4005, 'SKU-1005-01', 'SPU-1005', '{"spec":"standard"}', 88.00, 'ON_SALE'),
(4006, 'SKU-1006-01', 'SPU-1006', '{"spec":"11枝"}', 218.00, 'ON_SALE');

INSERT INTO t_inventory (id, warehouse_id, sku_id, available, locked, version) VALUES
(5001, 1001, 'SKU-1001-01', 50, 0, 0),
(5002, 1001, 'SKU-1002-01', 30, 0, 0),
(5003, 1001, 'SKU-1003-01', 80, 0, 0),
(5004, 1001, 'SKU-1004-01', 12, 0, 0),
(5005, 1001, 'SKU-1005-01', 40, 0, 0),
(5006, 1001, 'SKU-1006-01', 8,  0, 0),
(5007, 1002, 'SKU-1001-01', 20, 0, 0),
(5008, 1002, 'SKU-1003-01', 60, 0, 0),
(5009, 1003, 'SKU-1004-01', 15, 0, 0);

INSERT INTO t_banner (id, position, title, image_url, link, sort_no, status) VALUES
(6001, 'HOME_TOP',    '30分钟极速达 · 首单立减10元', 'https://cdn.example.com/banner/top-1.jpg', '/pages/index/index', 1, 'ONLINE'),
(6002, 'HOME_TOP',    '水果礼盒买一送一',              'https://cdn.example.com/banner/top-2.jpg', '/pages/product/detail?id=SPU-1001', 2, 'ONLINE'),
(6003, 'HOME_MIDDLE', '满29元免同城配送费',            'https://cdn.example.com/banner/mid-1.jpg', '/pages/cart/cart', 1, 'ONLINE');

INSERT INTO t_coupon (id, name, type, value, threshold, valid_from, valid_to, status) VALUES
(7001, '新客立减10元', 'FULL_REDUCTION', 10.00, 29.00, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 'ONLINE'),
(7002, '满99减20',     'FULL_REDUCTION', 20.00, 99.00, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 'ONLINE');

-- 演示用户与归因（openid 为脱敏示例值）
INSERT INTO t_user (id, openid, unionid, nickname, status) VALUES
(8001, 'oXxxxDemoUser001Masked', 'uXxxxDemoUnion001', '演示用户', 'NORMAL');
INSERT INTO t_referral (id, user_id, referrer_id, source, bind_time, bind_type) VALUES
(9001, 8001, 'REF-SOUTH-001', 'SOLAR_CODE', '2026-12-20 10:00:00', 'SILENT');

-- 演示订单状态流转日志（与 schema-trade.sql 样例订单对齐）
INSERT INTO t_order (id, order_no, user_id, warehouse_id, status, amount, delivery_fee, discount, pay_amount,
                     pay_expire_at, idempotency_key, address_json, greeting_card, created_at)
VALUES (900001, 'O202612220000901', 'U202612220001', 1001, 'WAIT_ACCEPT', 29.90, 0.00, 0.00, 29.90,
        '2026-12-22 10:10:00', 'seed-wait-accept-901',
        '{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001"}',
        '生日快乐', '2026-12-22 10:00:00');
INSERT INTO t_order_item (id, order_no, sku_id, spu_id, title, qty, unit_price, amount, snapshot_id)
VALUES (900002, 'O202612220000901', 'SKU-1001-01', 'SPU-1001', '夏日清凉水果礼盒', 1, 29.90, 29.90, 'SNAP-202612220000901');
INSERT INTO t_order_snapshot (id, snapshot_no, order_no, items_json, subsidy, split_ratio_json, created_at)
VALUES (900003, 'SNAP-202612220000901', 'O202612220000901',
        '[{"skuId":"SKU-1001-01","spuId":"SPU-1001","title":"夏日清凉水果礼盒","qty":1,"unitPrice":"29.90","amount":"29.90"}]',
        5.00, '{"warehouse":0.20,"market":0.05,"hq":0.75}', '2026-12-22 10:00:00');
INSERT INTO t_payment (id, pay_no, order_no, channel, amount, status, paid_at, created_at)
VALUES (900004, 'P202612220000901', 'O202612220000901', 'WECHAT_PAY', 29.90, 'SUCCESS',
        '2026-12-22 10:00:30', '2026-12-22 10:00:05');
INSERT INTO t_order (id, order_no, user_id, warehouse_id, status, amount, delivery_fee, discount, pay_amount,
                     pay_expire_at, idempotency_key, address_json, greeting_card, created_at)
VALUES (900011, 'O202612220000902', 'U202612220001', 1001, 'WAIT_ACCEPT', 68.00, 0.00, 0.00, 68.00,
        '2026-12-22 10:20:00', 'seed-wait-accept-902',
        '{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001"}',
        NULL, '2026-12-22 10:10:00'),
       (900021, 'O202612220000903', 'U202612220001', 1001, 'COMPLETED', 29.90, 0.00, 0.00, 29.90,
        '2026-12-22 10:30:00', 'seed-completed-903',
        '{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001"}',
        NULL, '2026-12-22 10:20:00');
INSERT INTO t_order_item (id, order_no, sku_id, spu_id, title, qty, unit_price, amount, snapshot_id)
VALUES (900012, 'O202612220000902', 'SKU-1002-01', 'SPU-1002', '现磨精品咖啡套装', 1, 68.00, 68.00, 'SNAP-202612220000902'),
       (900022, 'O202612220000903', 'SKU-1001-01', 'SPU-1001', '夏日清凉水果礼盒', 1, 29.90, 29.90, 'SNAP-202612220000903');
INSERT INTO t_order_snapshot (id, snapshot_no, order_no, items_json, subsidy, split_ratio_json, created_at)
VALUES (900013, 'SNAP-202612220000902', 'O202612220000902',
        '[{"skuId":"SKU-1002-01","spuId":"SPU-1002","title":"现磨精品咖啡套装","qty":1,"unitPrice":"68.00","amount":"68.00"}]',
        5.00, '{"warehouse":0.20,"market":0.05,"hq":0.75}', '2026-12-22 10:10:00'),
       (900023, 'SNAP-202612220000903', 'O202612220000903',
        '[{"skuId":"SKU-1001-01","spuId":"SPU-1001","title":"夏日清凉水果礼盒","qty":1,"unitPrice":"29.90","amount":"29.90"}]',
        5.00, '{"warehouse":0.20,"market":0.05,"hq":0.75}', '2026-12-22 10:20:00');
INSERT INTO t_payment (id, pay_no, order_no, channel, amount, status, paid_at, created_at)
VALUES (900014, 'P202612220000902', 'O202612220000902', 'WECHAT_PAY', 68.00, 'SUCCESS',
        '2026-12-22 10:10:30', '2026-12-22 10:10:05'),
       (900024, 'P202612220000903', 'O202612220000903', 'WECHAT_PAY', 29.90, 'SUCCESS',
        '2026-12-22 10:20:30', '2026-12-22 10:20:05');
INSERT INTO t_order (id, order_no, user_id, warehouse_id, status, amount, delivery_fee, discount, pay_amount,
                     pay_expire_at, idempotency_key, address_json, greeting_card, created_at)
VALUES (900031, 'O202612220000904', 'U202612220001', 1001, 'DELIVERING', 29.90, 0.00, 0.00, 29.90,
        '2026-12-22 10:40:00', 'seed-delivering-904',
        '{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001"}',
        NULL, '2026-12-22 10:30:00');
INSERT INTO t_order_item (id, order_no, sku_id, spu_id, title, qty, unit_price, amount, snapshot_id)
VALUES (900032, 'O202612220000904', 'SKU-1001-01', 'SPU-1001', '夏日清凉水果礼盒', 1, 29.90, 29.90, 'SNAP-202612220000904');
INSERT INTO t_order_snapshot (id, snapshot_no, order_no, items_json, subsidy, split_ratio_json, created_at)
VALUES (900033, 'SNAP-202612220000904', 'O202612220000904',
        '[{"skuId":"SKU-1001-01","spuId":"SPU-1001","title":"夏日清凉水果礼盒","qty":1,"unitPrice":"29.90","amount":"29.90"}]',
        5.00, '{"warehouse":0.20,"market":0.05,"hq":0.75}', '2026-12-22 10:30:00');
INSERT INTO t_payment (id, pay_no, order_no, channel, amount, status, paid_at, created_at)
VALUES (900034, 'P202612220000904', 'O202612220000904', 'WECHAT_PAY', 29.90, 'SUCCESS',
        '2026-12-22 10:30:30', '2026-12-22 10:30:05');
INSERT INTO t_order (id, order_no, user_id, warehouse_id, status, amount, delivery_fee, discount, pay_amount,
                     pay_expire_at, idempotency_key, paid_at, completed_at, address_json, created_at)
VALUES (900041, 'O202612220000905', 'U202612220001', 1001, 'REFUNDING', 29.90, 0.00, 0.00, 29.90,
        '2026-12-22 10:50:00', 'seed-refunding-905', '2026-12-22 10:40:30', '2026-12-22 11:10:00',
        '{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001"}',
        '2026-12-22 10:40:00');
INSERT INTO t_order_item (id, order_no, sku_id, spu_id, title, qty, unit_price, amount, snapshot_id)
VALUES (900042, 'O202612220000905', 'SKU-1001-01', 'SPU-1001', '夏日清凉水果礼盒', 1, 29.90, 29.90, 'SNAP-202612220000905');
INSERT INTO t_order_snapshot (id, snapshot_no, order_no, items_json, subsidy, split_ratio_json, created_at)
VALUES (900043, 'SNAP-202612220000905', 'O202612220000905',
        '[{"skuId":"SKU-1001-01","spuId":"SPU-1001","title":"夏日清凉水果礼盒","qty":1,"unitPrice":"29.90","amount":"29.90"}]',
        5.00, '{"warehouse":0.20,"market":0.05,"hq":0.75}', '2026-12-22 10:40:00');
INSERT INTO t_payment (id, pay_no, order_no, channel, amount, status, paid_at, created_at)
VALUES (900044, 'P202612220000905', 'O202612220000905', 'WECHAT_PAY', 29.90, 'SUCCESS',
        '2026-12-22 10:40:30', '2026-12-22 10:40:05');
INSERT INTO t_refund (id, refund_no, order_no, user_id, amount, reason, status, created_at)
VALUES (900045, 'R202612220000905', 'O202612220000905', 'U202612220001', 29.90, '商品与描述不符', 'ARBITRATING',
        '2026-12-22 11:20:00');
INSERT INTO t_settlement_ledger (id, order_no, party_type, party_id, ratio, amount, status, period, created_at) VALUES
(900051, 'O202612220000905', 'WAREHOUSE', 'WH-1001', 0.2000, 5.98, 'LEDGERED', '2026-12', '2026-12-22 11:10:00'),
(900052, 'O202612220000905', 'MARKET',    'MKT-001', 0.0500, 1.50, 'LEDGERED', '2026-12', '2026-12-22 11:10:00'),
(900053, 'O202612220000905', 'HQ',        'HQ-001',  0.7500, 22.42, 'LEDGERED', '2026-12', '2026-12-22 11:10:00');
INSERT INTO t_profit_share (id, share_no, order_no, merchant_id, party_type, amount, trigger_at, status, created_at) VALUES
(900061, 'SH20261222111000001', 'O202612220000905', 'MCH-1001', 'WAREHOUSE', 5.98,  '2026-12-23 11:10:00', 'PENDING', '2026-12-22 11:10:00'),
(900062, 'SH20261222111000002', 'O202612220000905', 'MCH-1001', 'MARKET',    1.50,  '2026-12-23 11:10:00', 'PENDING', '2026-12-22 11:10:00'),
(900063, 'SH20261222111000003', 'O202612220000905', 'MCH-1001', 'HQ',        22.42, '2026-12-23 11:10:00', 'PENDING', '2026-12-22 11:10:00');
INSERT INTO t_order (id, order_no, user_id, warehouse_id, status, amount, delivery_fee, discount, pay_amount,
                     pay_expire_at, idempotency_key, paid_at, address_json, created_at)
VALUES (900071, 'O202612220000906', 'U202612220001', 1001, 'WAIT_ACCEPT', 68.00, 0.00, 0.00, 68.00,
        '2026-12-22 11:00:00', 'seed-wait-accept-906', '2026-12-22 10:50:30',
        '{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001"}',
        '2026-12-22 10:50:00');
INSERT INTO t_order_item (id, order_no, sku_id, spu_id, title, qty, unit_price, amount, snapshot_id)
VALUES (900072, 'O202612220000906', 'SKU-1002-01', 'SPU-1002', '现磨精品咖啡套装', 1, 68.00, 68.00, 'SNAP-202612220000906');
INSERT INTO t_order_snapshot (id, snapshot_no, order_no, items_json, subsidy, split_ratio_json, created_at)
VALUES (900073, 'SNAP-202612220000906', 'O202612220000906',
        '[{"skuId":"SKU-1002-01","spuId":"SPU-1002","title":"现磨精品咖啡套装","qty":1,"unitPrice":"68.00","amount":"68.00"}]',
        5.00, '{"warehouse":0.20,"market":0.05,"hq":0.75}', '2026-12-22 10:50:00');
INSERT INTO t_payment (id, pay_no, order_no, channel, amount, status, paid_at, created_at)
VALUES (900074, 'P202612220000906', 'O202612220000906', 'WECHAT_PAY', 68.00, 'SUCCESS',
        '2026-12-22 10:50:30', '2026-12-22 10:50:05');
-- A completed fixture order with its share schedule already due.
INSERT INTO t_profit_share (id,share_no,order_no,merchant_id,party_type,amount,trigger_at,status,created_at) VALUES
(990001,'P3-W','O202612220000903','MCH-W','WAREHOUSE',5.98,DATE_SUB(NOW(),INTERVAL 1 HOUR),'PENDING',DATE_SUB(NOW(),INTERVAL 25 HOUR)),
(990002,'P3-M','O202612220000903','MCH-M','MARKET',1.50,DATE_SUB(NOW(),INTERVAL 1 HOUR),'PENDING',DATE_SUB(NOW(),INTERVAL 25 HOUR)),
(990003,'P3-H','O202612220000903','MCH-H','HQ',22.42,DATE_SUB(NOW(),INTERVAL 1 HOUR),'PENDING',DATE_SUB(NOW(),INTERVAL 25 HOUR));
INSERT INTO t_settlement_ledger (id,order_no,party_type,party_id,ratio,amount,status,period,created_at) VALUES
(990011,'O202612220000903','WAREHOUSE','WH-1001',0.20,5.98,'LEDGERED','2026-12',CURRENT_TIMESTAMP),
(990012,'O202612220000903','MARKET','MKT-001',0.05,1.50,'LEDGERED','2026-12',CURRENT_TIMESTAMP),
(990013,'O202612220000903','HQ','HQ-001',0.75,22.42,'LEDGERED','2026-12',CURRENT_TIMESTAMP);

INSERT INTO t_order_status_log (id, order_no, from_status, to_status, operator, remark, created_at) VALUES
(910001, 'O202612220000901', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:00:00'),
(910002, 'O202612220000901', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:00:30'),
(910003, 'O202612220000902', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:10:00'),
(910004, 'O202612220000902', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:10:30'),
(910005, 'O202612220000903', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:20:00'),
(910006, 'O202612220000903', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:20:30'),
(910007, 'O202612220000903', 'WAIT_ACCEPT', 'PICKING', 'WAREHOUSE', '仓库接单', '2026-12-22 10:21:00'),
(910008, 'O202612220000903', 'PICKING', 'DELIVERING', 'RIDER', '骑手取货配送', '2026-12-22 10:28:00'),
(910009, 'O202612220000903', 'DELIVERING', 'COMPLETED', 'CONSUMER', '确认签收', '2026-12-22 10:40:00'),
(910010, 'O202612220000904', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:30:00'),
(910011, 'O202612220000904', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:30:30'),
(910012, 'O202612220000904', 'WAIT_ACCEPT', 'PICKING', 'WAREHOUSE', '仓库接单', '2026-12-22 10:31:00'),
(910013, 'O202612220000904', 'PICKING', 'DELIVERING', 'RIDER', '骑手取货配送', '2026-12-22 10:35:00'),
(910014, 'O202612220000905', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:40:00'),
(910015, 'O202612220000905', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:40:30'),
(910016, 'O202612220000905', 'WAIT_ACCEPT', 'COMPLETED', 'CONSUMER', '确认签收并触发清分记账', '2026-12-22 11:10:00'),
(910017, 'O202612220000905', 'COMPLETED', 'REFUNDING', 'USER', '申请退款: 商品与描述不符', '2026-12-22 11:20:00'),
(910018, 'O202612220000906', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:50:00'),
(910019, 'O202612220000906', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:50:30');

-- 演示配送单（与 schema-trade.sql 样例对齐，用于验证骑手实时轨迹与倒计时）
INSERT INTO t_delivery (id, delivery_no, order_no, provider, rider_name, rider_phone, status, track_json,
                        attempts, fee, tip_amount, eta_minutes, eta_at, created_at)
VALUES
(920001, 'D202612220000904', 'O202612220000904', 'PAOTUI-A', '李骑手', '138****5678', 'DELIVERING', NULL,
 1, 5.00, 0.00, 28, DATE_ADD(NOW(), INTERVAL 12 MINUTE), NOW()),
(920002, 'D202612220000902', 'O202612220000902', 'PAOTUI-A', NULL, NULL, 'WAIT_ACCEPT', NULL,
 1, 5.00, 0.00, 28, DATE_ADD(NOW(), INTERVAL 28 MINUTE), NOW()),
(920003, 'D202612220000903', 'O202612220000903', 'PAOTUI-A', '王骑手', '139****4321', 'SIGNED',
 '[{"lng":113.950,"lat":22.540,"at":"2026-12-22 10:28:00"},{"lng":113.958,"lat":22.536,"at":"2026-12-22 10:35:00"},{"lng":113.964,"lat":22.532,"at":"2026-12-22 10:42:00"}]',
 1, 5.00, 0.00, 28, '2026-12-22 10:45:00', '2026-12-22 10:20:30');

-- 异步对账单导出任务（CSV / EXCEL）

COMMIT;
