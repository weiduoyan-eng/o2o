-- H2 开发态表结构（对齐 infra/sql/schema.sql 的 t_warehouse / t_fence / t_inventory）
CREATE TABLE IF NOT EXISTS t_warehouse (
  id            BIGINT PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  owner_id      VARCHAR(64) NOT NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'OFFLINE',
  audit_result  VARCHAR(16) DEFAULT NULL,
  audit_remark  VARCHAR(255) DEFAULT NULL,
  lng           DECIMAL(10,7) NOT NULL,
  lat           DECIMAL(10,7) NOT NULL,
  radius        INT NOT NULL DEFAULT 3000,
  business_hours VARCHAR(64) NOT NULL DEFAULT '09:00-22:00',
  phone         VARCHAR(32) DEFAULT NULL,
  address       VARCHAR(255) DEFAULT NULL,
  deleted       TINYINT NOT NULL DEFAULT 0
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

-- 轻量订单视图：用于围栏删除时检查是否仍有在途覆盖订单（MySQL 环境复用主库 t_order）
CREATE TABLE IF NOT EXISTS t_order (
  id           BIGINT PRIMARY KEY,
  order_no     VARCHAR(32) NOT NULL,
  warehouse_id BIGINT NOT NULL,
  status       VARCHAR(24) NOT NULL DEFAULT 'PENDING_PAY'
);

-- 开发态在途订单：绑定 1002 仓，用于验证删除 2002 围栏返回 40901
INSERT INTO t_order (id, order_no, warehouse_id, status) VALUES
(9001, 'O2O-DEV-0001', 1002, 'DELIVERING');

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

CREATE TABLE IF NOT EXISTS t_op_log (
  id            BIGINT PRIMARY KEY,
  order_no      VARCHAR(32) DEFAULT NULL,
  from_status   VARCHAR(24) DEFAULT NULL,
  to_status     VARCHAR(24) DEFAULT NULL,
  operator      VARCHAR(64) NOT NULL COMMENT '操作人/系统',
  operator_role VARCHAR(16) DEFAULT NULL COMMENT 'HQ/WAREHOUSE/MARKET/CONSUMER/SYSTEM',
  action        VARCHAR(64) DEFAULT NULL COMMENT '操作动作',
  remark        VARCHAR(500) DEFAULT NULL,
  trace_id      VARCHAR(64) DEFAULT NULL COMMENT '全链路追踪ID',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_order_no (order_no),
  KEY idx_created (created_at)
);
