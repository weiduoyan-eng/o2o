-- ============================================================
-- 同城闪送 O2O 系统 · 全量建表脚本
-- 依据：总体框架方案 §7 数据模型 + openapi.yaml schemas
-- MySQL 8.0 / utf8mb4 / InnoDB / 主键 BIGINT 雪花 ID
-- M10 结构脚本。演示数据单独执行 demo-data.sql。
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
  UNIQUE KEY uk_ledger_order_party (order_no, party_type),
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

CREATE TABLE IF NOT EXISTS t_secondary_merchant (
  party_id VARCHAR(64) PRIMARY KEY,
  application_ref VARCHAR(64) NOT NULL UNIQUE,
  merchant_id VARCHAR(64) NULL UNIQUE,
  status VARCHAR(16) NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
