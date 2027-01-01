-- H2 开发态表结构（对齐 infra/sql/schema.sql 的 t_warehouse / t_fence / t_sku / t_inventory）
CREATE TABLE IF NOT EXISTS t_warehouse (
  id             BIGINT PRIMARY KEY,
  name           VARCHAR(100) NOT NULL,
  owner_id       VARCHAR(64) NOT NULL,
  status         VARCHAR(16) NOT NULL DEFAULT 'OFFLINE',
  audit_result   VARCHAR(16) DEFAULT NULL,
  lng            DECIMAL(10,7) NOT NULL,
  lat            DECIMAL(10,7) NOT NULL,
  radius         INT NOT NULL DEFAULT 3000,
  business_hours VARCHAR(64) NOT NULL DEFAULT '09:00-22:00',
  phone          VARCHAR(32) DEFAULT NULL,
  address        VARCHAR(255) DEFAULT NULL,
  deleted        TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_fence (
  id            BIGINT PRIMARY KEY,
  warehouse_id  BIGINT NOT NULL,
  district      VARCHAR(64) NOT NULL,
  polygon_json  VARCHAR(2000) NOT NULL,
  version       INT NOT NULL DEFAULT 1,
  enabled       TINYINT NOT NULL DEFAULT 1,
  deleted       TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_sku (
  id        BIGINT PRIMARY KEY,
  sku_id    VARCHAR(64) NOT NULL,
  spu_id    VARCHAR(64) NOT NULL,
  spec_json VARCHAR(500) DEFAULT NULL,
  price     DECIMAL(10,2) NOT NULL,
  status    VARCHAR(16) NOT NULL DEFAULT 'ON_SALE'
);

CREATE TABLE IF NOT EXISTS t_inventory (
  id           BIGINT PRIMARY KEY,
  warehouse_id BIGINT NOT NULL,
  sku_id       VARCHAR(64) NOT NULL,
  available    INT NOT NULL DEFAULT 0,
  locked       INT NOT NULL DEFAULT 0,
  version      INT NOT NULL DEFAULT 0
);

INSERT INTO t_warehouse (id, name, owner_id, status, audit_result, lng, lat, radius, business_hours, phone, address) VALUES
(1001, '南山科技园前置仓', 'W-001', 'ONLINE', 'PASS', 113.9500000, 22.5400000, 3000, '09:00-22:00', '138****0001', '深圳市南山区科技园南区 A1'),
(1002, '福田中心前置仓', 'W-002', 'ONLINE', 'PASS', 114.0600000, 22.5500000, 3500, '08:30-23:00', '138****0002', '深圳市福田区中心三路 B2'),
(1003, '罗湖东门前置仓', 'W-003', 'BUSY',  'PASS', 114.1300000, 22.5480000, 2800, '10:00-21:30', '138****0003', '深圳市罗湖区东门中路 C3');

INSERT INTO t_fence (id, warehouse_id, district, polygon_json, version, enabled) VALUES
(2001, 1001, '南山区', '[[113.93,22.55],[113.97,22.55],[113.97,22.52],[113.93,22.52]]', 1, 1),
(2002, 1002, '福田区', '[[114.04,22.57],[114.08,22.57],[114.08,22.53],[114.04,22.53]]', 1, 1),
(2003, 1003, '罗湖区', '[[114.11,22.56],[114.15,22.56],[114.15,22.53],[114.11,22.53]]', 1, 1);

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

CREATE TABLE IF NOT EXISTS t_product (
  id        BIGINT PRIMARY KEY,
  spu_id    VARCHAR(64) NOT NULL,
  title     VARCHAR(200) NOT NULL,
  price     DECIMAL(10,2) NOT NULL,
  status    VARCHAR(16) NOT NULL DEFAULT 'ON_SALE',
  bundle_json TEXT DEFAULT NULL,
  deleted   TINYINT NOT NULL DEFAULT 0
);

INSERT INTO t_product (id, spu_id, title, price) VALUES
(3001, 'SPU-1001', '夏日清凉水果礼盒', 29.90),
(3002, 'SPU-1002', '现磨精品咖啡套装', 68.00),
(3003, 'SPU-1003', '有机蔬菜净菜包', 19.90),
(3004, 'SPU-1004', '网红草莓慕斯蛋糕', 128.00),
(3005, 'SPU-1005', '进口零食大礼包', 88.00),
(3006, 'SPU-1006', '鲜花速递 · 浪漫玫瑰', 218.00);

UPDATE t_product SET bundle_json='[{"name":"麒麟西瓜","qty":1},{"name":"阳光玫瑰葡萄","qty":1}]' WHERE spu_id='SPU-1001';

CREATE TABLE IF NOT EXISTS t_referral (
  user_id BIGINT PRIMARY KEY,
  referrer_id VARCHAR(64) NOT NULL
);

CREATE TABLE IF NOT EXISTS t_order (
  referrer_id VARCHAR(64),
  id              BIGINT PRIMARY KEY,
  order_no        VARCHAR(32) NOT NULL,
  user_id         VARCHAR(64) NOT NULL,
  warehouse_id    BIGINT NOT NULL,
  status          VARCHAR(24) NOT NULL DEFAULT 'PENDING_PAY',
  amount          DECIMAL(10,2) NOT NULL,
  delivery_fee    DECIMAL(10,2) NOT NULL DEFAULT 0,
  discount        DECIMAL(10,2) NOT NULL DEFAULT 0,
  pay_amount      DECIMAL(10,2) NOT NULL,
  pay_expire_at   DATETIME DEFAULT NULL,
  idempotency_key VARCHAR(64) DEFAULT NULL,
  paid_at         DATETIME DEFAULT NULL,
  completed_at    DATETIME DEFAULT NULL,
  address_json    TEXT NOT NULL,
  greeting_card   VARCHAR(40) DEFAULT NULL,
  cancel_reason   VARCHAR(255) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  UNIQUE KEY uk_idempotency (idempotency_key)
);

CREATE TABLE IF NOT EXISTS t_order_item (
  id         BIGINT PRIMARY KEY,
  order_no   VARCHAR(32) NOT NULL,
  sku_id     VARCHAR(64) NOT NULL,
  spu_id     VARCHAR(64) NOT NULL,
  title      VARCHAR(200) NOT NULL,
  qty        INT NOT NULL,
  unit_price DECIMAL(10,2) NOT NULL,
  amount     DECIMAL(10,2) NOT NULL,
  snapshot_id VARCHAR(32) DEFAULT NULL
);

CREATE TABLE IF NOT EXISTS t_order_snapshot (
  id               BIGINT PRIMARY KEY,
  snapshot_no      VARCHAR(32) NOT NULL,
  order_no         VARCHAR(32) NOT NULL,
  items_json       TEXT NOT NULL,
  subsidy          DECIMAL(10,2) NOT NULL DEFAULT 0,
  split_ratio_json TEXT NOT NULL,
  created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_snap_order_no (order_no),
  UNIQUE KEY uk_snapshot_no (snapshot_no)
);

CREATE TABLE IF NOT EXISTS t_inventory_reservation (
  id        BIGINT PRIMARY KEY,
  order_no  VARCHAR(32) NOT NULL,
  sku_id    VARCHAR(64) NOT NULL,
  qty       INT NOT NULL,
  expire_at DATETIME NOT NULL,
  status    VARCHAR(16) NOT NULL DEFAULT 'RESERVED',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_sku (order_no, sku_id)
);

CREATE TABLE IF NOT EXISTS t_payment (
  id           BIGINT PRIMARY KEY,
  pay_no       VARCHAR(32) NOT NULL,
  order_no     VARCHAR(32) NOT NULL,
  channel      VARCHAR(24) NOT NULL DEFAULT 'WECHAT_PAY',
  amount       DECIMAL(10,2) NOT NULL,
  status       VARCHAR(16) NOT NULL DEFAULT 'INIT',
  callback_raw TEXT DEFAULT NULL,
  paid_at      DATETIME DEFAULT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME DEFAULT NULL,
  UNIQUE KEY uk_pay_no (pay_no),
  UNIQUE KEY uk_pay_order (order_no)
);

CREATE TABLE IF NOT EXISTS t_refund (
  id              BIGINT PRIMARY KEY,
  refund_no       VARCHAR(32) NOT NULL,
  order_no        VARCHAR(32) NOT NULL,
  user_id         VARCHAR(64) NOT NULL,
  amount          DECIMAL(10,2) NOT NULL,
  reason          VARCHAR(500) NOT NULL,
  evidence_json   TEXT DEFAULT NULL,
  status          VARCHAR(16) NOT NULL DEFAULT 'ARBITRATING',
  idempotency_key VARCHAR(64) DEFAULT NULL,
  callback_raw    TEXT DEFAULT NULL,
  refunded_at     DATETIME DEFAULT NULL,
  rollback_no     VARCHAR(32) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME DEFAULT NULL,
  UNIQUE KEY uk_refund_no (refund_no),
  UNIQUE KEY uk_refund_idempotency (idempotency_key),
  KEY idx_refund_order (order_no)
);

CREATE TABLE IF NOT EXISTS t_settlement_check (
  order_no VARCHAR(32) PRIMARY KEY,
  result VARCHAR(32) NOT NULL,
  checked_at DATETIME NOT NULL,
  KEY idx_check_result (result,order_no)
);

CREATE TABLE IF NOT EXISTS t_settlement_ledger (
  reversed_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  id         BIGINT PRIMARY KEY,
  order_no   VARCHAR(32) NOT NULL,
  party_type VARCHAR(16) NOT NULL,
  party_id   VARCHAR(64) NOT NULL,
  ratio      DECIMAL(5,4) NOT NULL,
  amount     DECIMAL(10,2) NOT NULL,
  status     VARCHAR(16) NOT NULL DEFAULT 'LEDGERED',
  period     VARCHAR(8) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_ledger_order_party (order_no, party_type),
  KEY idx_ledger_period (period)
);

CREATE TABLE IF NOT EXISTS t_profit_share (
  id           BIGINT PRIMARY KEY,
  share_no     VARCHAR(32) NOT NULL,
  order_no     VARCHAR(32) NOT NULL,
  merchant_id  VARCHAR(64) NOT NULL,
  party_type   VARCHAR(16) NOT NULL,
  amount       DECIMAL(10,2) NOT NULL,
  trigger_at   DATETIME NOT NULL,
  status       VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  rollback_no  VARCHAR(32) DEFAULT NULL,
  callback_status VARCHAR(16) DEFAULT NULL,
  callback_at  DATETIME DEFAULT NULL,
  callback_raw TEXT DEFAULT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_share_no (share_no),
  KEY idx_share_order (order_no)
);

CREATE TABLE IF NOT EXISTS t_profit_share_rollback (
  id          BIGINT PRIMARY KEY,
  rollback_no VARCHAR(32) NOT NULL,
  share_no    VARCHAR(32) NOT NULL,
  order_no    VARCHAR(32) NOT NULL,
  refund_no   VARCHAR(32) NOT NULL,
  party_type  VARCHAR(16) NOT NULL,
  amount      DECIMAL(10,2) NOT NULL,
  status      VARCHAR(16) NOT NULL DEFAULT 'ROLLBACKED',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_rollback_no (rollback_no),
  UNIQUE KEY uk_rollback_share (share_no),
  KEY idx_rollback_order (order_no)
);

CREATE TABLE IF NOT EXISTS t_order_status_log (
  id          BIGINT PRIMARY KEY,
  order_no    VARCHAR(32) NOT NULL,
  from_status VARCHAR(24) DEFAULT NULL,
  to_status   VARCHAR(24) NOT NULL,
  operator    VARCHAR(64) NOT NULL DEFAULT 'SYSTEM',
  remark      VARCHAR(255) DEFAULT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_status_log_order (order_no, id)
);

CREATE TABLE IF NOT EXISTS t_delivery (
  id           BIGINT PRIMARY KEY,
  delivery_no  VARCHAR(32) NOT NULL,
  order_no     VARCHAR(32) NOT NULL,
  provider     VARCHAR(32) NOT NULL,
  rider_name   VARCHAR(32) DEFAULT NULL,
  rider_phone  VARCHAR(32) DEFAULT NULL,
  status       VARCHAR(24) NOT NULL DEFAULT 'CREATED',
  track_json   TEXT DEFAULT NULL,
  attempts     INT NOT NULL DEFAULT 1,
  fee          DECIMAL(10,2) DEFAULT NULL,
  tip_amount   DECIMAL(10,2) NOT NULL DEFAULT 0,
  eta_minutes  INT DEFAULT NULL,
  eta_at       DATETIME DEFAULT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME DEFAULT NULL,
  UNIQUE KEY uk_delivery_no (delivery_no),
  KEY idx_delivery_order (order_no)
);

CREATE TABLE IF NOT EXISTS t_delivery_attempt (
  id         BIGINT PRIMARY KEY,
  order_no   VARCHAR(32) NOT NULL,
  provider   VARCHAR(32) NOT NULL,
  attempt_no INT NOT NULL,
  status     VARCHAR(16) NOT NULL,
  reason     VARCHAR(128) DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_attempt_order (order_no, id)
);

CREATE TABLE IF NOT EXISTS t_delivery_tip_log (
  id                BIGINT PRIMARY KEY,
  delivery_no       VARCHAR(32) NOT NULL,
  order_no          VARCHAR(32) NOT NULL,
  amount            DECIMAL(10,2) NOT NULL,
  cumulative_amount DECIMAL(10,2) NOT NULL,
  idempotency_key   VARCHAR(128) DEFAULT NULL,
  reason            VARCHAR(128) DEFAULT NULL,
  created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_tip_idem (idempotency_key),
  KEY idx_tip_delivery (delivery_no, id)
);

CREATE TABLE IF NOT EXISTS t_delivery_escalation_log (
  id              BIGINT PRIMARY KEY,
  delivery_no     VARCHAR(32) NOT NULL,
  order_no        VARCHAR(32) NOT NULL,
  action          VARCHAR(24) NOT NULL,
  reason          VARCHAR(24) NOT NULL,
  provider_before VARCHAR(32) DEFAULT NULL,
  provider_after  VARCHAR(32) DEFAULT NULL,
  tip_amount      DECIMAL(10,2) NOT NULL DEFAULT 0,
  call_result     VARCHAR(32) DEFAULT NULL,
  idempotency_key VARCHAR(128) DEFAULT NULL,
  remark          VARCHAR(255) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_escalation_idem (idempotency_key),
  KEY idx_escalation_delivery (delivery_no, id)
);

CREATE TABLE IF NOT EXISTS t_callback_log (
  id            BIGINT PRIMARY KEY,
  callback_type VARCHAR(24) NOT NULL DEFAULT 'PAYMENT',
  idem_key      VARCHAR(128) DEFAULT NULL,
  pay_no        VARCHAR(32) DEFAULT NULL,
  refund_no     VARCHAR(32) DEFAULT NULL,
  order_no      VARCHAR(32) DEFAULT NULL,
  result        VARCHAR(16) DEFAULT NULL,
  amount        DECIMAL(10,2) DEFAULT NULL,
  sign          VARCHAR(128) DEFAULT NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'RECEIVED',
  reason        VARCHAR(255) DEFAULT NULL,
  delivery_no   VARCHAR(32) DEFAULT NULL,
  rollback_no   VARCHAR(32) DEFAULT NULL,
  share_no      VARCHAR(40) DEFAULT NULL,
  raw_json      TEXT DEFAULT NULL,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME DEFAULT NULL,
  UNIQUE KEY uk_callback_idem (idem_key),
  KEY idx_callback_order (order_no)
);

-- 状态机流转与后台操作审计日志（对齐 infra/sql/schema.sql 的 t_op_log）
CREATE TABLE IF NOT EXISTS t_op_log (
  id            BIGINT PRIMARY KEY,
  order_no      VARCHAR(32) DEFAULT NULL,
  from_status   VARCHAR(24) DEFAULT NULL,
  to_status     VARCHAR(24) DEFAULT NULL,
  operator      VARCHAR(64) NOT NULL,
  operator_role VARCHAR(16) DEFAULT NULL,
  action        VARCHAR(64) DEFAULT NULL,
  remark        VARCHAR(500) DEFAULT NULL,
  trace_id      VARCHAR(64) DEFAULT NULL,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_op_order_no (order_no),
  KEY idx_op_created (created_at)
);

-- 开发态样例：已支付待接单订单（用于验证退款/签收等支付后状态接口）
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

-- 开发态样例：配送中订单（用于验证确认签收与清分记账）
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

-- 开发态样例：订单状态机流转日志（审计）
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
(910013, 'O202612220000904', 'PICKING', 'DELIVERING', 'RIDER', '骑手取货配送', '2026-12-22 10:35:00');

-- 开发态样例：退款仲裁中订单（用于验证退款回调与 V2 分账回退）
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

INSERT INTO t_order_status_log (id, order_no, from_status, to_status, operator, remark, created_at) VALUES
(910014, 'O202612220000905', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:40:00'),
(910015, 'O202612220000905', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:40:30'),
(910016, 'O202612220000905', 'WAIT_ACCEPT', 'COMPLETED', 'CONSUMER', '确认签收并触发清分记账', '2026-12-22 11:10:00'),
(910017, 'O202612220000905', 'COMPLETED', 'REFUNDING', 'USER', '申请退款: 商品与描述不符', '2026-12-22 11:20:00');

-- 开发态样例：已支付待发单订单（用于验证创建三方配送单与运力切换）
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

INSERT INTO t_order_status_log (id, order_no, from_status, to_status, operator, remark, created_at) VALUES
(910018, 'O202612220000906', NULL, 'PENDING_PAY', 'USER', '订单创建', '2026-12-22 10:50:00'),
(910019, 'O202612220000906', 'PENDING_PAY', 'WAIT_ACCEPT', 'SYSTEM', '支付回调成功', '2026-12-22 10:50:30');

-- 开发态样例配送单（用于验证骑手实时轨迹与送达倒计时）
INSERT INTO t_delivery (id, delivery_no, order_no, provider, rider_name, rider_phone, status, track_json,
                        attempts, fee, tip_amount, eta_minutes, eta_at, created_at)
VALUES
(920001, 'D202612220000904', 'O202612220000904', 'PAOTUI-A', '李骑手', '138****5678', 'DELIVERING', NULL,
 1, 5.00, 0.00, 28, DATEADD('MINUTE', 12, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP),
(920002, 'D202612220000902', 'O202612220000902', 'PAOTUI-A', NULL, NULL, 'WAIT_ACCEPT', NULL,
 1, 5.00, 0.00, 28, DATEADD('MINUTE', 28, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP),
(920003, 'D202612220000903', 'O202612220000903', 'PAOTUI-A', '王骑手', '139****4321', 'SIGNED',
 '[{"lng":113.950,"lat":22.540,"at":"2026-12-22 10:28:00"},{"lng":113.958,"lat":22.536,"at":"2026-12-22 10:35:00"},{"lng":113.964,"lat":22.532,"at":"2026-12-22 10:42:00"}]',
 1, 5.00, 0.00, 28, '2026-12-22 10:45:00', '2026-12-22 10:20:30');

-- 异步对账单导出任务（CSV / EXCEL）
CREATE TABLE IF NOT EXISTS t_export_task (
  id              BIGINT PRIMARY KEY,
  task_id         VARCHAR(40) NOT NULL,
  period          VARCHAR(7) NOT NULL,
  party_id        VARCHAR(64) DEFAULT NULL,
  format          VARCHAR(8) NOT NULL,
  status          VARCHAR(16) NOT NULL DEFAULT 'PROCESSING',
  file_name       VARCHAR(128) DEFAULT NULL,
  row_count       INT NOT NULL DEFAULT 0,
  content         BLOB DEFAULT NULL,
  notify_channel  VARCHAR(24) DEFAULT NULL,
  notify_content  VARCHAR(255) DEFAULT NULL,
  idempotency_key VARCHAR(128) DEFAULT NULL,
  fail_reason     VARCHAR(255) DEFAULT NULL,
  created_by      VARCHAR(64) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finished_at     DATETIME DEFAULT NULL,
  UNIQUE KEY uk_export_task_no (task_id),
  UNIQUE KEY uk_export_idem (idempotency_key)
);

-- V2 电商收付通自动分账执行单（延迟队列触发，重复触发幂等）
CREATE TABLE IF NOT EXISTS t_profit_share_execution (
  id              BIGINT PRIMARY KEY,
  order_no        VARCHAR(32) NOT NULL,
  share_no        VARCHAR(40) NOT NULL,
  idempotency_key VARCHAR(128) DEFAULT NULL,
  status          VARCHAR(16) NOT NULL DEFAULT 'SUCCESS',
  receivers_json  VARCHAR(512) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_ps_exec_order (order_no),
  UNIQUE KEY uk_ps_exec_share (share_no),
  UNIQUE KEY uk_ps_exec_idem (idempotency_key)
);

-- V2 分账/回退回调失败告警与人工处理队列
CREATE TABLE IF NOT EXISTS t_manual_review_queue (
  id          BIGINT PRIMARY KEY,
  queue_no    VARCHAR(40) NOT NULL,
  alert_type  VARCHAR(32) NOT NULL,
  biz_type    VARCHAR(16) NOT NULL,
  biz_no      VARCHAR(40) DEFAULT NULL,
  order_no    VARCHAR(32) DEFAULT NULL,
  reason      VARCHAR(255) NOT NULL,
  status      VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  raw_json    TEXT DEFAULT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  processed_at DATETIME DEFAULT NULL,
  UNIQUE KEY uk_mr_queue_no (queue_no),
  KEY idx_mr_order (order_no)
);

-- 站内告警消息（分账回调失败通知）
CREATE TABLE IF NOT EXISTS t_alert_message (
  id          BIGINT PRIMARY KEY,
  channel     VARCHAR(24) NOT NULL DEFAULT 'IN_APP',
  alert_type  VARCHAR(32) NOT NULL,
  title       VARCHAR(128) NOT NULL,
  content     VARCHAR(255) NOT NULL,
  biz_no      VARCHAR(40) DEFAULT NULL,
  order_no    VARCHAR(32) DEFAULT NULL,
  status      VARCHAR(16) NOT NULL DEFAULT 'UNREAD',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_alert_order (order_no)
);

-- 语音外呼记录（仓库接单超时提醒）
CREATE TABLE IF NOT EXISTS t_voice_call (
  id               BIGINT PRIMARY KEY,
  call_id          VARCHAR(40) NOT NULL,
  phone            VARCHAR(32) NOT NULL,
  warehouse_id     VARCHAR(32) NOT NULL,
  order_no         VARCHAR(32) NOT NULL,
  delivery_no      VARCHAR(32) DEFAULT NULL,
  template         VARCHAR(64) NOT NULL DEFAULT 'WAREHOUSE_ACCEPT_TIMEOUT',
  status           VARCHAR(24) NOT NULL DEFAULT 'CALLED',
  duration_seconds INT NOT NULL DEFAULT 18,
  call_result      VARCHAR(32) DEFAULT NULL,
  idempotency_key  VARCHAR(128) DEFAULT NULL,
  remark           VARCHAR(255) DEFAULT NULL,
  created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_voice_call_id (call_id),
  UNIQUE KEY uk_voice_call_idem (idempotency_key),
  KEY idx_voice_call_order (order_no),
  KEY idx_voice_call_created (created_at)
);

-- 站内信 / 模板消息推送记录
CREATE TABLE IF NOT EXISTS t_notification (
  id              BIGINT PRIMARY KEY,
  message_id      VARCHAR(40) NOT NULL,
  user_id         VARCHAR(64) NOT NULL,
  channel         VARCHAR(24) NOT NULL DEFAULT 'IN_APP',
  template        VARCHAR(64) NOT NULL,
  params_json     TEXT DEFAULT NULL,
  title           VARCHAR(128) DEFAULT NULL,
  content         VARCHAR(255) DEFAULT NULL,
  status          VARCHAR(16) NOT NULL DEFAULT 'SENT',
  idempotency_key VARCHAR(128) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_notification_id (message_id),
  UNIQUE KEY uk_notification_idem (idempotency_key),
  KEY idx_notification_user (user_id),
  KEY idx_notification_created (created_at)
);

CREATE TABLE IF NOT EXISTS t_greeting_card (
  card_id VARCHAR(36) PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  content VARCHAR(40) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_card_owner (user_id,created_at)
);

CREATE TABLE IF NOT EXISTS t_secondary_merchant (
  party_id VARCHAR(64) PRIMARY KEY,
  application_ref VARCHAR(64) NOT NULL UNIQUE,
  merchant_id VARCHAR(64) NULL UNIQUE,
  status VARCHAR(16) NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
