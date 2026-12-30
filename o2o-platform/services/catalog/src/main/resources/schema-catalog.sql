-- H2 开发态表结构（对齐 infra/sql/schema.sql 的 t_banner / t_product / t_sku / t_inventory）
CREATE TABLE IF NOT EXISTS t_banner (
  id         BIGINT PRIMARY KEY,
  position   VARCHAR(24) NOT NULL,
  title      VARCHAR(100) DEFAULT NULL,
  image_url  VARCHAR(500) NOT NULL,
  link       VARCHAR(500) DEFAULT NULL,
  sort_no    INT NOT NULL DEFAULT 0,
  status     VARCHAR(16) NOT NULL DEFAULT 'ONLINE',
  valid_from DATETIME DEFAULT NULL,
  valid_to   DATETIME DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_product (
  id                    BIGINT PRIMARY KEY,
  spu_id                VARCHAR(64) NOT NULL,
  title                 VARCHAR(200) NOT NULL,
  subtitle              VARCHAR(255) DEFAULT NULL,
  price                 DECIMAL(10,2) NOT NULL,
  original_price        DECIMAL(10,2) DEFAULT NULL,
  cover_url             VARCHAR(500) DEFAULT NULL,
  shelf_code            VARCHAR(32) DEFAULT NULL,
  category_id           VARCHAR(64) DEFAULT NULL,
  is_bundle             TINYINT NOT NULL DEFAULT 0,
  bundle_json           TEXT DEFAULT NULL,
  support_greeting_card TINYINT NOT NULL DEFAULT 0,
  greeting_card_limit   INT NOT NULL DEFAULT 20,
  status                VARCHAR(16) NOT NULL DEFAULT 'ON_SALE',
  sort_no               INT NOT NULL DEFAULT 0,
  deleted               TINYINT NOT NULL DEFAULT 0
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

INSERT INTO t_banner (id, position, title, image_url, link, sort_no, status, valid_from, valid_to) VALUES
(6001, 'HOME_TOP',    '30分钟极速达 · 首单立减10元', 'https://cdn.example.com/banner/top-1.jpg', '/pages/index/index', 1, 'ONLINE', NULL, NULL),
(6002, 'HOME_TOP',    '水果礼盒买一送一',              'https://cdn.example.com/banner/top-2.jpg', '/pages/product/detail?id=SPU-1001', 2, 'ONLINE', '2026-01-01 00:00:00', '2027-12-31 23:59:59'),
(6003, 'HOME_MIDDLE', '满29元免同城配送费',            'https://cdn.example.com/banner/mid-1.jpg', '/pages/cart/cart', 1, 'ONLINE', NULL, NULL),
(6004, 'HOME_TOP',    '已过期活动',                    'https://cdn.example.com/banner/expired.jpg', '/pages/index/index', 0, 'ONLINE', '2025-01-01 00:00:00', '2025-12-31 23:59:59'),
(6005, 'HOME_MIDDLE', '已下线活动',                    'https://cdn.example.com/banner/offline.jpg', '/pages/index/index', 0, 'OFFLINE', NULL, NULL);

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

CREATE TABLE IF NOT EXISTS t_greeting_card (
  card_id VARCHAR(36) PRIMARY KEY,
  user_id VARCHAR(64) NOT NULL,
  content VARCHAR(40) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_card_owner (user_id,created_at)
);
