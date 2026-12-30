-- ============================================================
-- 同城闪送 O2O 系统 · 全量建表脚本
-- 依据：总体框架方案 §7 数据模型 + openapi.yaml schemas
-- MySQL 8.0 / utf8mb4 / InnoDB / 主键 BIGINT 雪花 ID
-- 版本：1.0.0  日期：2026-12-22
-- ============================================================

CREATE DATABASE IF NOT EXISTS o2o_platform
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE o2o_platform;

-- ------------------------------------------------------------
-- 1. 仓库 / 分仓档案
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_warehouse (
  id            BIGINT PRIMARY KEY COMMENT '仓库ID（雪花）',
  name          VARCHAR(100) NOT NULL COMMENT '仓库名称',
  owner_id      VARCHAR(64)  NOT NULL COMMENT '联营商/负责人ID',
  status        VARCHAR(16)  NOT NULL DEFAULT 'OFFLINE' COMMENT 'ONLINE/OFFLINE/BUSY',
  audit_result  VARCHAR(16)  DEFAULT NULL COMMENT 'PASS/REJECT',
  audit_remark  VARCHAR(255) DEFAULT NULL COMMENT '审核备注',
  lng           DECIMAL(10,7) NOT NULL COMMENT '经度 GCJ-02',
  lat           DECIMAL(10,7) NOT NULL COMMENT '纬度 GCJ-02',
  radius        INT NOT NULL DEFAULT 3000 COMMENT '配送半径（米）',
  business_hours VARCHAR(64) NOT NULL DEFAULT '09:00-22:00' COMMENT '营业时间',
  phone         VARCHAR(32)  DEFAULT NULL COMMENT '仓库联系电话',
  address       VARCHAR(255) DEFAULT NULL COMMENT '仓库地址',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  KEY idx_status (status),
  KEY idx_owner (owner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='仓库/分仓档案';

-- ------------------------------------------------------------
-- 2. 电子围栏
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_fence (
  id            BIGINT PRIMARY KEY COMMENT '围栏ID',
  warehouse_id  BIGINT NOT NULL COMMENT '所属仓库ID',
  district      VARCHAR(64) NOT NULL COMMENT '区县名称',
  polygon_json  TEXT NOT NULL COMMENT '多边形顶点 JSON [[lng,lat],...]',
  version       INT NOT NULL DEFAULT 1 COMMENT '版本号',
  enabled       TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT NOT NULL DEFAULT 0,
  KEY idx_warehouse (warehouse_id),
  KEY idx_district (district)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='区县多边形电子围栏';

-- ------------------------------------------------------------
-- 3. 商品 SPU
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_product (
  id                    BIGINT PRIMARY KEY COMMENT '商品ID',
  spu_id                VARCHAR(64) NOT NULL COMMENT 'SPU 编码',
  title                 VARCHAR(200) NOT NULL COMMENT '商品标题',
  subtitle              VARCHAR(255) DEFAULT NULL COMMENT '副标题',
  price                 DECIMAL(10,2) NOT NULL COMMENT '售价（元）',
  original_price        DECIMAL(10,2) DEFAULT NULL COMMENT '划线价',
  cover_url             VARCHAR(500) DEFAULT NULL COMMENT '封面图',
  shelf_code            VARCHAR(32) DEFAULT NULL COMMENT '货架码 A-01',
  category_id           VARCHAR(64) DEFAULT NULL COMMENT '分类ID',
  is_bundle             TINYINT NOT NULL DEFAULT 0 COMMENT '是否套装',
  bundle_json           TEXT DEFAULT NULL COMMENT '套装内容物 JSON [{name,qty,imageUrl}]',
  support_greeting_card TINYINT NOT NULL DEFAULT 0 COMMENT '是否支持贺卡',
  greeting_card_limit   INT NOT NULL DEFAULT 20 COMMENT '贺卡字数上限',
  status                VARCHAR(16) NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE/OFF_SALE',
  sort_no               INT NOT NULL DEFAULT 0 COMMENT '排序',
  created_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted               TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_spu_id (spu_id),
  KEY idx_shelf_code (shelf_code),
  KEY idx_category (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品 SPU 与套装内容物';

-- ------------------------------------------------------------
-- 4. 商品 SKU
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_sku (
  id         BIGINT PRIMARY KEY COMMENT 'SKU 主键',
  sku_id     VARCHAR(64) NOT NULL COMMENT 'SKU 编码（对外）',
  spu_id     VARCHAR(64) NOT NULL COMMENT '所属 SPU',
  spec_json  VARCHAR(500) DEFAULT NULL COMMENT '规格 JSON',
  price      DECIMAL(10,2) NOT NULL COMMENT 'SKU 售价',
  status     VARCHAR(16) NOT NULL DEFAULT 'ON_SALE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_sku_id (sku_id),
  KEY idx_spu (spu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品 SKU';

-- ------------------------------------------------------------
-- 5. 仓库维度库存（乐观锁 + Redis 预占双写）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_inventory (
  id           BIGINT PRIMARY KEY,
  warehouse_id BIGINT NOT NULL COMMENT '仓库ID',
  sku_id       VARCHAR(64) NOT NULL COMMENT 'SKU 编码',
  available    INT NOT NULL DEFAULT 0 COMMENT '可售库存',
  locked       INT NOT NULL DEFAULT 0 COMMENT '预占库存',
  version      INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_wh_sku (warehouse_id, sku_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='仓库维度库存';

-- ------------------------------------------------------------
-- 6. 用户
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_user (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '用户ID',
  openid     VARCHAR(128) NOT NULL COMMENT '微信 openid（脱敏存储）',
  unionid    VARCHAR(128) DEFAULT NULL COMMENT '微信 unionid',
  nickname   VARCHAR(64) DEFAULT NULL COMMENT '昵称',
  avatar_url VARCHAR(500) DEFAULT NULL COMMENT '头像',
  phone      VARCHAR(32) DEFAULT NULL COMMENT '手机号',
  status     VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_openid (openid),
  KEY idx_unionid (unionid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='C 端用户';

-- ------------------------------------------------------------
-- 7. 归因绑定（首次终身有效，不可覆盖）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_referral (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL COMMENT '用户ID',
  referrer_id VARCHAR(64) NOT NULL COMMENT '推广码：分仓/异业门店/市场部',
  source      VARCHAR(16) NOT NULL DEFAULT 'SOLAR_CODE' COMMENT 'SOLAR_CODE/POSTER/SHARE',
  bind_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次绑定时间',
  bind_type   VARCHAR(16) NOT NULL DEFAULT 'SILENT' COMMENT 'SILENT/AUTHORIZED',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user (user_id),
  KEY idx_referrer (referrer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='referrer_id 首次静默归因绑定';

-- ------------------------------------------------------------
-- 8. 订单主表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_order (
  id             BIGINT PRIMARY KEY,
  order_no       VARCHAR(32) NOT NULL COMMENT '订单号',
  user_id        VARCHAR(64) NOT NULL,
  warehouse_id   BIGINT NOT NULL COMMENT '履约仓库',
  status         VARCHAR(24) NOT NULL DEFAULT 'PENDING_PAY' COMMENT '订单状态机状态',
  amount         DECIMAL(10,2) NOT NULL COMMENT '商品金额',
  delivery_fee   DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '配送费',
  discount       DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '优惠',
  pay_amount     DECIMAL(10,2) NOT NULL COMMENT '实付',
  pay_expire_at  DATETIME DEFAULT NULL COMMENT '支付截止时间（10min）',
  idempotency_key VARCHAR(64) DEFAULT NULL COMMENT '下单幂等键（40903 返回已创建订单）',
  referrer_id    VARCHAR(64) DEFAULT NULL COMMENT '订单归因快照',
  address_json   TEXT NOT NULL COMMENT '收货地址快照',
  greeting_card  VARCHAR(20) DEFAULT NULL COMMENT '贺卡内容',
  paid_at        DATETIME DEFAULT NULL,
  completed_at   DATETIME DEFAULT NULL,
  cancel_reason  VARCHAR(255) DEFAULT NULL,
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  UNIQUE KEY uk_idempotency (idempotency_key),
  KEY idx_user_status (user_id, status),
  KEY idx_warehouse (warehouse_id),
  KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单主表';

-- ------------------------------------------------------------
-- 9. 订单明细
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_order_item (
  id          BIGINT PRIMARY KEY,
  order_no    VARCHAR(32) NOT NULL,
  sku_id      VARCHAR(64) NOT NULL,
  spu_id      VARCHAR(64) NOT NULL,
  title       VARCHAR(200) NOT NULL COMMENT '商品标题快照',
  qty         INT NOT NULL,
  unit_price  DECIMAL(10,2) NOT NULL COMMENT '下单时单价快照',
  amount      DECIMAL(10,2) NOT NULL,
  snapshot_id VARCHAR(32) DEFAULT NULL,
  KEY idx_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细（价格快照）';

-- ------------------------------------------------------------
-- 10. 订单快照（价格 / 补贴 / 分账比例固化）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_order_snapshot (
  id              BIGINT PRIMARY KEY,
  snapshot_no     VARCHAR(32) NOT NULL,
  order_no        VARCHAR(32) NOT NULL,
  items_json      TEXT NOT NULL COMMENT '商品与价格快照',
  subsidy         DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '配送补贴',
  split_ratio_json TEXT NOT NULL COMMENT '{"warehouse":0.2,"market":0.05,"hq":0.75}',
  referrer_id     VARCHAR(64) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  UNIQUE KEY uk_snapshot_no (snapshot_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单快照：后续调价不影响历史账单';

-- ------------------------------------------------------------
-- 11. 库存预占流水（10min 关单释放依据）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_inventory_reservation (
  id         BIGINT PRIMARY KEY,
  order_no   VARCHAR(32) NOT NULL,
  sku_id     VARCHAR(64) NOT NULL,
  qty        INT NOT NULL,
  expire_at  DATETIME NOT NULL COMMENT '预占过期时间',
  status     VARCHAR(16) NOT NULL DEFAULT 'RESERVED' COMMENT 'RESERVED/RELEASED/CONFIRMED',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_sku (order_no, sku_id),
  KEY idx_expire (expire_at),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存预占流水';

-- ------------------------------------------------------------
-- 12. 支付单与回调原文
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_payment (
  id           BIGINT PRIMARY KEY,
  pay_no       VARCHAR(32) NOT NULL COMMENT '支付单号',
  order_no     VARCHAR(32) NOT NULL,
  channel      VARCHAR(24) NOT NULL DEFAULT 'WECHAT_PAY',
  amount       DECIMAL(10,2) NOT NULL,
  status       VARCHAR(16) NOT NULL DEFAULT 'INIT' COMMENT 'INIT/SUCCESS/FAIL/REFUNDED',
  callback_raw TEXT DEFAULT NULL COMMENT '回调原文（审计）',
  paid_at      DATETIME DEFAULT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_pay_no (pay_no),
  KEY idx_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付单与回调原文';

-- ------------------------------------------------------------
-- 13. 配送单、轨迹与运力切换
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_delivery (
  id           BIGINT PRIMARY KEY,
  delivery_no  VARCHAR(32) NOT NULL,
  order_no     VARCHAR(32) NOT NULL,
  provider     VARCHAR(32) NOT NULL COMMENT '三方跑腿服务商',
  rider_id     VARCHAR(64) DEFAULT NULL,
  rider_name   VARCHAR(32) DEFAULT NULL,
  rider_phone  VARCHAR(32) DEFAULT NULL COMMENT '脱敏',
  status       VARCHAR(24) NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/ACCEPTED/PICKED/DELIVERING/SIGNED/CANCELLED',
  track_json   TEXT DEFAULT NULL COMMENT '轨迹 JSON 数组',
  attempts     INT NOT NULL DEFAULT 1 COMMENT '发单尝试次数',
  fee          DECIMAL(10,2) DEFAULT NULL COMMENT '配送费',
  tip_amount   DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '追加小费',
  eta_minutes  INT DEFAULT NULL,
  eta_at       DATETIME DEFAULT NULL COMMENT '预计送达时间',
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_delivery_no (delivery_no),
  KEY idx_order_no (order_no),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配送单、轨迹与运力切换记录';

-- ------------------------------------------------------------
-- 13b. 三方发单尝试与运力切换审计
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_delivery_attempt (
  id         BIGINT PRIMARY KEY,
  order_no   VARCHAR(32) NOT NULL,
  provider   VARCHAR(32) NOT NULL,
  attempt_no INT NOT NULL,
  status     VARCHAR(16) NOT NULL COMMENT 'SUCCESS/FAILED',
  reason     VARCHAR(128) DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_attempt_order (order_no, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='三方发单尝试与运力切换审计';

-- ------------------------------------------------------------
-- 13c. 发单超时自动加价（追加小费）审计
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_delivery_tip_log (
  id                BIGINT PRIMARY KEY,
  delivery_no       VARCHAR(32) NOT NULL,
  order_no          VARCHAR(32) NOT NULL,
  amount            DECIMAL(10,2) NOT NULL COMMENT '本次追加小费',
  cumulative_amount DECIMAL(10,2) NOT NULL COMMENT '累计小费',
  idempotency_key   VARCHAR(128) DEFAULT NULL COMMENT '可选幂等键',
  reason            VARCHAR(128) DEFAULT NULL COMMENT '触发原因：RIDER_TIMEOUT_AUTO_TIP',
  created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_tip_idem (idempotency_key),
  KEY idx_tip_delivery (delivery_no, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发单超时自动加价审计';

-- ------------------------------------------------------------
-- 13d. 聚合配送超时治理审计
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_delivery_escalation_log (
  id              BIGINT PRIMARY KEY,
  delivery_no     VARCHAR(32) NOT NULL,
  order_no        VARCHAR(32) NOT NULL,
  action          VARCHAR(24) NOT NULL COMMENT 'VOICE_CALL/ADD_TIP/SWITCH_PROVIDER/ALERT',
  reason          VARCHAR(24) NOT NULL COMMENT 'WAREHOUSE_TIMEOUT/RIDER_TIMEOUT/DELIVERY_TIMEOUT',
  provider_before VARCHAR(32) DEFAULT NULL,
  provider_after  VARCHAR(32) DEFAULT NULL,
  tip_amount      DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT 'ADD_TIP 动作追加金额',
  call_result     VARCHAR(32) DEFAULT NULL COMMENT '语音外呼结果：MOCK_DIALED/DISABLED',
  idempotency_key VARCHAR(128) DEFAULT NULL,
  remark          VARCHAR(255) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_escalation_idem (idempotency_key),
  KEY idx_escalation_delivery (delivery_no, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聚合配送超时治理审计';

-- ------------------------------------------------------------
-- 14. 清分记账流水（MVP：20:5:75）
-- ------------------------------------------------------------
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
  party_type VARCHAR(16) NOT NULL COMMENT 'WAREHOUSE/MARKET/HQ',
  party_id   VARCHAR(64) NOT NULL COMMENT '分仓/市场部/总部账户ID',
  ratio      DECIMAL(5,4) NOT NULL COMMENT '快照分账比例 0.2000/0.0500/0.7500',
  amount     DECIMAL(10,2) NOT NULL,
  status     VARCHAR(16) NOT NULL DEFAULT 'LEDGERED' COMMENT 'LEDGERED/SHARING/SHARED/ROLLBACKED',
  period     VARCHAR(8) NOT NULL COMMENT '账期 YYYY-MM',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_order_no (order_no),
  KEY idx_party (party_type, party_id),
  KEY idx_period (period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='清分记账流水（MVP）';

-- ------------------------------------------------------------
-- 15. V2 电商收付通分账 / 回退流水
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_profit_share (
  id           BIGINT PRIMARY KEY,
  share_no     VARCHAR(32) NOT NULL COMMENT '分账单号',
  order_no     VARCHAR(32) NOT NULL,
  merchant_id  VARCHAR(64) NOT NULL COMMENT '二级商户号',
  party_type   VARCHAR(16) NOT NULL,
  amount       DECIMAL(10,2) NOT NULL,
  trigger_at   DATETIME NOT NULL COMMENT '签收24h后触发时间',
  status       VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SHARED/ROLLBACKED/FAILED',
  rollback_no  VARCHAR(32) DEFAULT NULL COMMENT '回退单号',
  callback_status VARCHAR(16) DEFAULT NULL COMMENT 'V2 回调结果 SUCCESS/FAIL',
  callback_at  DATETIME DEFAULT NULL COMMENT 'V2 回调时间',
  callback_raw TEXT DEFAULT NULL COMMENT 'V2 回调原始报文',
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_share_no (share_no),
  KEY idx_order_no (order_no),
  KEY idx_trigger (trigger_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='V2 自动分账与退款回退流水';

-- ------------------------------------------------------------
-- 15a. V2 分账回退明细（退款回调按快照比例追回）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_profit_share_rollback (
  id          BIGINT PRIMARY KEY,
  rollback_no VARCHAR(32) NOT NULL COMMENT '回退单号',
  share_no    VARCHAR(32) NOT NULL COMMENT '原分账单号',
  order_no    VARCHAR(32) NOT NULL,
  refund_no   VARCHAR(32) NOT NULL,
  party_type  VARCHAR(16) NOT NULL,
  amount      DECIMAL(10,2) NOT NULL COMMENT '按快照比例追回金额',
  status      VARCHAR(16) NOT NULL DEFAULT 'ROLLBACKED',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_rollback_no (rollback_no),
  UNIQUE KEY uk_rollback_share (share_no),
  KEY idx_rollback_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='V2 分账回退明细';

-- ------------------------------------------------------------
-- 15b. 售后退款与仲裁单
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_refund (
  id              BIGINT PRIMARY KEY,
  refund_no       VARCHAR(32) NOT NULL COMMENT '退款单号',
  order_no        VARCHAR(32) NOT NULL,
  user_id         VARCHAR(64) NOT NULL,
  amount          DECIMAL(10,2) NOT NULL,
  reason          VARCHAR(500) NOT NULL,
  evidence_json   TEXT DEFAULT NULL COMMENT '凭证图片 URL 数组',
  status          VARCHAR(16) NOT NULL DEFAULT 'ARBITRATING' COMMENT 'ARBITRATING/REFUNDED/REFUND_FAILED',
  idempotency_key VARCHAR(64) DEFAULT NULL,
  callback_raw    TEXT DEFAULT NULL,
  refunded_at     DATETIME DEFAULT NULL,
  rollback_no     VARCHAR(32) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME DEFAULT NULL,
  UNIQUE KEY uk_refund_no (refund_no),
  UNIQUE KEY uk_refund_idempotency (idempotency_key),
  KEY idx_refund_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='售后退款与仲裁单';

-- ------------------------------------------------------------
-- 15c. 订单状态机流转日志（审计）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_order_status_log (
  id          BIGINT PRIMARY KEY,
  order_no    VARCHAR(32) NOT NULL COMMENT '订单号',
  from_status VARCHAR(24) DEFAULT NULL COMMENT '前置状态，创建时为 NULL',
  to_status   VARCHAR(24) NOT NULL COMMENT '后置状态',
  operator    VARCHAR(64) NOT NULL DEFAULT 'SYSTEM' COMMENT '操作人：USER/SYSTEM/WAREHOUSE/RIDER/HQ',
  remark      VARCHAR(255) DEFAULT NULL COMMENT '流转说明',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_status_log_order (order_no, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单状态机流转日志（审计）';

-- ------------------------------------------------------------
-- 15d. 三方回调日志（验签、幂等与异常落库告警）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_callback_log (
  id            BIGINT PRIMARY KEY,
  callback_type VARCHAR(24) NOT NULL DEFAULT 'PAYMENT',
  idem_key      VARCHAR(128) DEFAULT NULL COMMENT '验签通过后的幂等键：TYPE:bizNo:result',
  pay_no        VARCHAR(32) DEFAULT NULL,
  refund_no     VARCHAR(32) DEFAULT NULL,
  order_no      VARCHAR(32) DEFAULT NULL,
  result        VARCHAR(16) DEFAULT NULL,
  amount        DECIMAL(10,2) DEFAULT NULL,
  sign          VARCHAR(128) DEFAULT NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'RECEIVED' COMMENT 'RECEIVED/APPLIED/IGNORED/ERROR',
  reason        VARCHAR(255) DEFAULT NULL,
  delivery_no   VARCHAR(32) DEFAULT NULL,
  rollback_no   VARCHAR(32) DEFAULT NULL,
  share_no      VARCHAR(40) DEFAULT NULL COMMENT 'V2 分账/回退回调单号',
  raw_json      TEXT DEFAULT NULL,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME DEFAULT NULL,
  UNIQUE KEY uk_callback_idem (idem_key),
  KEY idx_callback_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='三方回调日志（验签、幂等与异常落库）';

-- ------------------------------------------------------------
-- 16. Banner（后台可编辑）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_banner (
  id         BIGINT PRIMARY KEY,
  position   VARCHAR(24) NOT NULL COMMENT 'HOME_TOP/HOME_MIDDLE',
  title      VARCHAR(100) DEFAULT NULL,
  image_url  VARCHAR(500) NOT NULL,
  link       VARCHAR(500) DEFAULT NULL,
  sort_no    INT NOT NULL DEFAULT 0,
  status     VARCHAR(16) NOT NULL DEFAULT 'ONLINE',
  valid_from DATETIME DEFAULT NULL,
  valid_to   DATETIME DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_position (position, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='首屏焦点 Banner';

-- ------------------------------------------------------------
-- 17. 优惠券（凑单/促销配置）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_coupon (
  id         BIGINT PRIMARY KEY,
  name       VARCHAR(100) NOT NULL,
  type       VARCHAR(24) NOT NULL COMMENT 'FULL_REDUCTION/DISCOUNT/FREE_DELIVERY',
  value      DECIMAL(10,2) NOT NULL,
  threshold  DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '满减门槛',
  valid_from DATETIME NOT NULL,
  valid_to   DATETIME NOT NULL,
  status     VARCHAR(16) NOT NULL DEFAULT 'ONLINE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券与促销配置';

-- ------------------------------------------------------------
-- 18. 操作审计日志（状态机流转 + 后台操作）
-- ------------------------------------------------------------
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='状态机流转与后台操作审计日志';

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
CREATE TABLE IF NOT EXISTS t_export_task (
  id              BIGINT PRIMARY KEY,
  task_id         VARCHAR(40) NOT NULL COMMENT '任务编号 EXP- 前缀',
  period          VARCHAR(7) NOT NULL COMMENT '账期 yyyy-MM',
  party_id        VARCHAR(64) DEFAULT NULL COMMENT '可选清分主体ID',
  format          VARCHAR(8) NOT NULL COMMENT 'CSV / EXCEL',
  status          VARCHAR(16) NOT NULL DEFAULT 'PROCESSING' COMMENT 'PROCESSING / SUCCESS / FAILED',
  file_name       VARCHAR(128) DEFAULT NULL COMMENT '导出文件名',
  row_count       INT NOT NULL DEFAULT 0 COMMENT '导出对账单条数',
  content         LONGBLOB DEFAULT NULL COMMENT '导出文件内容',
  notify_channel  VARCHAR(24) DEFAULT NULL COMMENT '通知渠道 IN_APP',
  notify_content  VARCHAR(255) DEFAULT NULL COMMENT '完成后的站内消息通知（含下载链接提示）',
  idempotency_key VARCHAR(128) DEFAULT NULL COMMENT '可选幂等键',
  fail_reason     VARCHAR(255) DEFAULT NULL COMMENT '失败原因',
  created_by      VARCHAR(64) DEFAULT NULL COMMENT '提交人',
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finished_at     DATETIME DEFAULT NULL,
  UNIQUE KEY uk_export_task_no (task_id),
  UNIQUE KEY uk_export_idem (idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='异步对账单导出任务';

-- V2 电商收付通自动分账执行单（延迟队列触发，重复触发幂等）
CREATE TABLE IF NOT EXISTS t_profit_share_execution (
  id              BIGINT PRIMARY KEY,
  order_no        VARCHAR(32) NOT NULL COMMENT '订单号',
  share_no        VARCHAR(40) NOT NULL COMMENT '分账单号 PS-...',
  idempotency_key VARCHAR(128) DEFAULT NULL COMMENT '幂等键',
  status          VARCHAR(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS / FAILED',
  receivers_json  VARCHAR(512) DEFAULT NULL COMMENT '二级商户接收方快照',
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_ps_exec_order (order_no),
  UNIQUE KEY uk_ps_exec_share (share_no),
  UNIQUE KEY uk_ps_exec_idem (idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='V2 自动分账执行单';

-- V2 分账/回退回调失败告警与人工处理队列
CREATE TABLE IF NOT EXISTS t_manual_review_queue (
  id          BIGINT PRIMARY KEY,
  queue_no    VARCHAR(40) NOT NULL COMMENT '队列单号 MR- 前缀',
  alert_type  VARCHAR(32) NOT NULL,
  biz_type    VARCHAR(16) NOT NULL COMMENT 'SHARE / ROLLBACK',
  biz_no      VARCHAR(40) DEFAULT NULL,
  order_no    VARCHAR(32) DEFAULT NULL,
  reason      VARCHAR(255) NOT NULL,
  status      VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / PROCESSED',
  raw_json    TEXT DEFAULT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  processed_at DATETIME DEFAULT NULL,
  UNIQUE KEY uk_mr_queue_no (queue_no),
  KEY idx_mr_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='V2 分账回调告警与人工处理队列';

-- 站内告警消息（分账回调失败通知）
CREATE TABLE IF NOT EXISTS t_alert_message (
  id          BIGINT PRIMARY KEY,
  channel     VARCHAR(24) NOT NULL DEFAULT 'IN_APP',
  alert_type  VARCHAR(32) NOT NULL,
  title       VARCHAR(128) NOT NULL,
  content     VARCHAR(255) NOT NULL,
  biz_no      VARCHAR(40) DEFAULT NULL,
  order_no    VARCHAR(32) DEFAULT NULL,
  status      VARCHAR(16) NOT NULL DEFAULT 'UNREAD' COMMENT 'UNREAD / READ',
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_alert_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内告警消息';

-- 语音外呼记录（仓库接单超时提醒）
CREATE TABLE IF NOT EXISTS t_voice_call (
  id               BIGINT PRIMARY KEY,
  call_id          VARCHAR(40) NOT NULL COMMENT 'VC-xxxx 外呼单号',
  phone            VARCHAR(32) NOT NULL COMMENT '脱敏手机号',
  warehouse_id     VARCHAR(32) NOT NULL,
  order_no         VARCHAR(32) NOT NULL,
  delivery_no      VARCHAR(32) DEFAULT NULL,
  template         VARCHAR(64) NOT NULL DEFAULT 'WAREHOUSE_ACCEPT_TIMEOUT',
  status           VARCHAR(24) NOT NULL DEFAULT 'CALLED' COMMENT 'CALLED / FAILED / NO_ANSWER',
  duration_seconds INT NOT NULL DEFAULT 18,
  call_result      VARCHAR(32) DEFAULT NULL COMMENT 'MOCK_DIALED / DISABLED',
  idempotency_key  VARCHAR(128) DEFAULT NULL,
  remark           VARCHAR(255) DEFAULT NULL,
  created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_voice_call_id (call_id),
  UNIQUE KEY uk_voice_call_idem (idempotency_key),
  KEY idx_voice_call_order (order_no),
  KEY idx_voice_call_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='语音外呼记录';

-- 站内信 / 模板消息推送记录
CREATE TABLE IF NOT EXISTS t_notification (
  id              BIGINT PRIMARY KEY,
  message_id      VARCHAR(40) NOT NULL,
  user_id         VARCHAR(64) NOT NULL,
  channel         VARCHAR(24) NOT NULL DEFAULT 'IN_APP' COMMENT 'IN_APP / TEMPLATE_MSG',
  template        VARCHAR(64) NOT NULL,
  params_json     TEXT DEFAULT NULL,
  title           VARCHAR(128) DEFAULT NULL,
  content         VARCHAR(255) DEFAULT NULL,
  status          VARCHAR(16) NOT NULL DEFAULT 'SENT' COMMENT 'SENT / FAILED',
  idempotency_key VARCHAR(128) DEFAULT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_notification_id (message_id),
  UNIQUE KEY uk_notification_idem (idempotency_key),
  KEY idx_notification_user (user_id),
  KEY idx_notification_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内信 / 模板消息推送记录';
CREATE TABLE IF NOT EXISTS t_api_receipt (
  scope_id CHAR(64) CHARACTER SET ascii PRIMARY KEY,
  fingerprint CHAR(64) CHARACTER SET ascii NOT NULL,
  payload MEDIUMTEXT NULL,
  expires_at DATETIME NOT NULL,
  INDEX idx_receipt_expiry(expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS t_greeting_card (
  card_id VARCHAR(36) PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  content VARCHAR(20) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_card_owner (user_id,created_at)
);
