# 同城闪送 O2O · 系统总体框架（工程骨架 + Mock 环境）

依据 `docs/openapi.yaml`（OpenAPI 3.0.3，56 个操作）与《同城闪送O2O_系统总体框架.html》搭建的第一阶段交付物，对应模块 **M10 数据库与接口先行**。

当前业务服务与 Mock 契约为 v1.13.0，详见 [离线接口手册](docs/同城闪送O2O_接口文档.html) 和 [P3 双端验收](docs/p3-validation.md)。修改 YAML 后需重新打包 Mock。

[M13 电商收付通](docs/m13-commerce-pay.md) 提供二级商户进件、到期分账、原路回退与渠道流水核对。

[M12 交付验收](docs/m12-acceptance.md) 提供一键回归、部署运维手册和三天试运行方案。

[M11 第三方适配](docs/m11-channels.md) 支持支付、配送、地图和外呼的沙箱桥接、重试及降级。

[M10 数据库与接口交付](docs/m10-delivery.md) 提供 34 张表、独立样例数据和 56 个可执行接口场景。

[M09 推广归因](docs/m09-referral.md) 覆盖首次扫码、并发绑定、重新登录及订单归因快照。

[M08 履约](docs/m08-fulfillment.md) 支持同仓凑单、配送定位与倒计时、签收和清分联动。

[M07 礼赠](docs/m07-gifts.md) 支持贺卡草稿、礼盒订单快照和可扫码的推广海报。

[M06 同城商城](docs/m06-storefront.md) 支持定位选仓、按仓搜索分页和半屏下单。

[M05 后台运营管理](docs/m05-admin.md) 支持库存版本校验、跨仓权限和共享库审计。

[M04 清分结算与自动对账](docs/m04-settlement.md) 已覆盖签收记账、全额及部分冲正和导出。现有 P4 数据库升级前请先备份并执行 [M04 增量脚本](infra/sql/upgrade-m04.sql)。

[M03 配送自动调度](docs/m03-dispatch.md) 已接入交易服务。HQ 使用第 33 号接口的 AUTO_CHECK 检查到期动作。外呼和运力使用开发适配器，告警写入总部站内信。

[P4 共享 MySQL 与 Redis 集成验收](docs/p4-validation.md) 已覆盖 56 个接口及交易双实例并发，详见[逐接口结果](docs/p4-matrix.md)。下文早期单接口记录保留开发过程，当前同键同参重放成功结果，同键异参返回 40903。

## 一、技术栈与范围

| 项 | 选型 |
|---|---|
| 后端 | Spring Boot 3.2.5 + Java 17（本机 JDK 21 兼容） |
| 构建 | Maven 3.9.4 多模块 |
| 基础能力 | 统一响应 / 错误码 / 幂等 / JWT / TraceId / 全局异常 |
| 数据库 | MySQL 8.0（35 张表 DDL + 初始化数据） |
| Mock | Spring WebMvc，56 个业务接口全覆盖，场景可切换 |

本次实现范围：**工程骨架 + 建表脚本 + Mock**。订单状态机、围栏选仓、库存预占、清分引擎等核心域代码，以及 Web 后台、Docker 基础设施，按后续阶段交付。

## 二、目录结构

```
o2o-platform/
├── pom.xml                    # parent，统一依赖版本与编译配置
├── shared/common/             # 统一响应、错误码、幂等、JWT、鉴权、TraceId
├── mock-server/               # 可运行 Mock Server（56 个业务接口）
├── adapters/                  # 三方适配层预留（支付/跑腿/地图/外呼）
├── infra/sql/schema.sql       # MySQL 建表脚本
├── infra/mock/                # Mock 规则扩展预留
├── docs/openapi.yaml          # 接口契约（唯一基线）
├── tests/                     # 测试预留
└── README.md
```

业务服务模块（`identity / catalog / trade / fulfillment / settlement / admin`）按框架文档 §8 预留，在核心域阶段接入。

## 三、快速启动

```bash
cd o2o-platform
mvn -q clean package -DskipTests
java -jar mock-server/target/mock-server-1.0.0-SNAPSHOT.jar
# 默认 8080 端口；换端口：java -jar ... --server.port=18080
```

本机 Maven 路径：`E:\Develop\maven3.9.4\bin\mvn`。

初始化数据库（可选，Mock 不依赖数据库）：

```bash
mysql -u root -p < infra/sql/schema.sql
# 仅联调空库加载演示数据
mysql -u root -p < infra/sql/demo-data.sql
```

自检：

```bash
curl http://localhost:8080/mock/health
curl http://localhost:8080/mock/scenarios     # 查看全部可用故障场景
curl "http://localhost:8080/mock/token?role=HQ&userId=U10001"   # 生成联调 JWT
```

## 四、接口调用示例

```bash
BASE=http://localhost:8080

# 1. 微信登录（POST 写接口必带 Idempotency-Key，返回真实 JWT）
curl -X POST "$BASE/api/v1/auth/wx-login" \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 11111111-1111-1111-1111-111111111111' \
  -d '{"code":"mock-code-001"}'

# 2. 动态选仓（需登录）
TOKEN=$(curl -s "$BASE/mock/token?role=CONSUMER" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
curl -H "Authorization: Bearer $TOKEN" "$BASE/api/v1/warehouses/route?lng=113.95&lat=22.54&skuIds=SKU-1001-01"

# 3. 受保护接口：先用 /mock/token 取 token
TOKEN=$(curl -s "$BASE/mock/token?role=HQ" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
curl -X POST "$BASE/api/v1/orders" \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" \
  -H 'Idempotency-Key: 22222222-2222-2222-2222-222222222222' \
  -d '{"items":[{"skuId":"SKU-1001-01","qty":1}],"warehouseId":"1001","address":{"receiver":"张先生","phone":"13800138000","detail":"深圳市南山区科技园南区A1"}}'

# 4. 支付回调签名和事件顺序见 tests/mock_acceptance.py 的 signature 和 exercise
```

## 五、故障场景切换

所有接口通过请求头 `X-Mock-Scenario` 切换，仅在该接口支持的场景列表中生效：

| Header 值 | 错误码 | 说明 |
|---|---|---|
| `biz-error` | 40901 | 通用业务失败 |
| `timeout` | 50003 | 三方超时（可用 `o2o.mock.timeout-delay-ms` 配置延迟） |
| `unavailable` | 50002 | 三方不可用 |
| `insufficient-stock` | 40902 | 库存不足 |
| `no-warehouse` | 40401 | 无可用仓库 |
| `unauthorized` | 40101 | 鉴权失败 |
| `state-conflict` | 40901 | 状态机冲突 |
| `order-timeout` | 41001 | 订单超时关单 |
| `already-bound` | 40904 | 归因已绑定 |

不传或传 `success` 走正常返回。

## 六、关键行为

- **幂等**：22 个 POST 写操作需要 UUID，同主体同路径同键同参在 24 小时内返回首次成功数据，异参返回 40903。回调按事件去重并校验 X-Sign 和 X-Timestamp。
- **鉴权**：Bearer JWT，公开路径（登录、商品浏览、三方回调、`/mock/**`）放行；角色 `CONSUMER/HQ/WAREHOUSE/MARKET`。
- **链路追踪**：每个请求生成或透传 `X-Trace-Id`，写入 MDC 并回写响应头。
- **统一响应**：`{code, message, data, traceId}`，code=0 成功，非 0 见 `ErrorCode` 枚举。

## 七、已知限制

1. Mock 数据与幂等键为内存态，服务重启即重置；生产需替换为 Redis。
2. JWT 密钥在 `application.yml`，生产必须外置到环境变量并轮换。
3. Mock 只保证契约形状与状态语义，不实现真实库存扣减、状态持久化和资金流。
4. 核心域业务代码、三方适配实现、Web 后台、Docker 编排不在本次范围。

## 八、交付清单

- [x] Maven 多模块工程骨架（parent / common / mock-server）
- [x] 统一基础设施：ApiResponse、ErrorCode、BizException、全局异常、TraceId、幂等、JWT、鉴权
- [x] MySQL 8 全量建表脚本：35 张表 + 索引 + 初始化数据
- [x] Mock Server：56 个业务接口全覆盖，9 种故障场景可切换
- [x] OpenAPI 契约落库到 `docs/openapi.yaml`
- [x] 构建验证通过；登录/选仓/下单/支付/回调/清分主链路与异常场景冒烟测试通过

## 九、历史开发记录

以下为各阶段当时的联调记录。回调验签、幂等响应、角色、签收条件等已在 1.2.0 更新，当前行为见上方 P3 双端验收。

采用前后端分离模式，一次交付一个接口，逐个确认后再继续。

| # | 接口 | 后端实现 | 前端页面 | 状态 |
|---|---|---|---|---|
| 01 | `POST /api/v1/auth/wx-login` | `services/identity` | `apps/web` 登录调试页 | ✅ 已联调通过 |
| 02 | `POST /api/v1/auth/refresh` | `services/identity` | `apps/web` 刷新区 | ✅ 已联调通过 |
| 03 | `GET /api/v1/users/me` | `services/identity` | `apps/web` 档案区 | ✅ 已联调通过 |
| 04 | `POST /api/v1/referral/bind` | `services/identity` | `apps/web` 归因绑定区 | ✅ 已联调通过 |
| 05 | `POST /api/v1/referral/poster` | `services/identity` | `apps/web` 分享海报区 | ✅ 已联调通过 |
| 06 | `GET /api/v1/geo/reverse` | `services/geo` | `apps/web` 逆地址解析区 | ✅ 已联调通过 |
| 07 | `GET /api/v1/warehouses/route` | `services/geo` | `apps/web` 核心选仓区 | ✅ 已联调通过 |
| 08 | `GET /api/v1/warehouses/nearby` | `services/geo` | `apps/web` 附近仓库区 | ✅ 已联调通过 |
| 09 | `GET /api/v1/fences` | `services/geo` | `apps/web` 电子围栏区（HQ） | ✅ 已联调通过 |
| 10 | `POST /api/v1/fences`、`PUT/DELETE /api/v1/fences/{id}` | `services/geo` | `apps/web` 围栏写操作区（HQ） | ✅ 已联调通过 |
| 11 | `GET /api/v1/banners` | `services/catalog` | `apps/web` 首屏 Banner 区（免鉴权） | ✅ 已联调通过 |
| 12 | `GET /api/v1/products` | `services/catalog` | `apps/web` 商品瀑布流区（免鉴权） | ✅ 已联调通过 |
| 13 | `GET /api/v1/products/{id}` | `services/catalog` | `apps/web` 商品详情区（免鉴权） | ✅ 已联调通过 |
| 14 | `GET /api/v1/products/{id}/stock` | `services/catalog` | `apps/web` 实时库存区（C 端） | ✅ 已联调通过 |
| 15 | `POST /api/v1/cart/topup-suggest` | `services/catalog` | `apps/web` 智能凑单区（C 端） | ✅ 已联调通过 |
| 16 | `POST /api/v1/greeting-cards` | `services/catalog` | `apps/web` 手写贺卡区（C 端 · 幂等键必填） | ✅ 已联调通过 |
| 17 | `POST /api/v1/orders/precheck` | `services/trade` | `apps/web` 下单预校验区（C 端） | ✅ 已联调通过 |
| 18 | `POST /api/v1/orders` | `services/trade` | `apps/web` 核心下单区（C 端 · 幂等键必填） | ✅ 已联调通过 |
| 19 | `GET /api/v1/orders` | `services/trade` | `apps/web` 订单列表区（C 端） | ✅ 已联调通过 |
| 20 | `GET /api/v1/orders/{orderNo}` | `services/trade` | `apps/web` 订单详情区（C 端） | ✅ 已联调通过 |
| 21 | `POST /api/v1/orders/{orderNo}/pay` | `services/trade` | `apps/web` 发起支付区（C 端） | ✅ 已联调通过 |
| 22 | `POST /api/v1/orders/{orderNo}/cancel` | `services/trade` | `apps/web` 取消订单区（C 端） | ✅ 已联调通过 |
| 23 | `POST /api/v1/orders/{orderNo}/refund` | `services/trade` | `apps/web` 申请退款区（C 端） | ✅ 已联调通过 |
| 24 | `POST /api/v1/orders/{orderNo}/confirm-receipt` | `services/trade` | `apps/web` 确认签收区（C 端/骑手） | ✅ 已联调通过 |
| 25 | `GET /api/v1/orders/{orderNo}/status-log` | `services/trade` | `apps/web` 状态机流转日志区（后台 HQ） | ✅ 已联调通过 |
| 26 | `POST /api/v1/callbacks/payment` | `services/trade` | `apps/web` 支付结果回调区（三方免鉴权验签） | ✅ 已联调通过 |
| 27 | `POST /api/v1/callbacks/refund` | `services/trade` | `apps/web` 退款结果回调区（三方免鉴权验签 + V2 分账回退） | ✅ 已联调通过 |
| 28 | `POST /api/v1/deliveries` | `services/trade` | `apps/web` 创建三方配送单区（内部/后台 + 运力重试切换） | ✅ 已联调通过 |
| 29 | `GET /api/v1/deliveries/{deliveryNo}/track` | `services/trade` | `apps/web` 骑手实时轨迹区（C 端 + 倒计时） | ✅ 已联调通过 |
| 30 | `POST /api/v1/deliveries/{deliveryNo}/tip` | `services/trade` | `apps/web` 超时自动加价区（内部 HQ + 配置阈值/幂等） | ✅ 已联调通过 |
| 31 | `POST /api/v1/deliveries/{deliveryNo}/escalate` | `services/trade` | `apps/web` 超时治理区（语音外呼 / 加价 / 切换运力） | ✅ 已联调通过 |
| 32 | `POST /api/v1/callbacks/delivery` | `services/trade` | `apps/web` 配送状态与轨迹回调区（三方免鉴权验签） | ✅ 已联调通过 |
| 33 | `GET /api/v1/settlements/ledger` | `services/trade` | `apps/web` 清分流水明细区（HQ 鉴权 + 多维筛选/分页） | ✅ 已联调通过 |
| 34 | `GET /api/v1/settlements/summary` | `services/trade` | `apps/web` 清分汇总统计区（按主体 / 账期聚合） | ✅ 已联调通过 |
| 35 | `GET /api/v1/settlements/statements` | `services/trade` | `apps/web` 多方对账单列表区（按周期/主体生成） | ✅ 已联调通过 |
| 36 | `POST /api/v1/settlements/statements/export` | `services/trade` | `apps/web` 异步导出对账单区（CSV / EXCEL + 任务轮询/下载） | ✅ 已联调通过 |
| 37 | `POST /api/v2/profit-share/execute` | `services/trade` | `apps/web` V2 分账执行区（24h 延迟队列 + 幂等） | ✅ 已联调通过 |
| 38 | `POST /api/v2/profit-share/rollback` | `services/trade` | `apps/web` V2 分账回退区（按快照比例追回 + 幂等） | ✅ 已联调通过 |
| 39 | `POST /api/v2/callbacks/profit-share` | `services/trade` | `apps/web` V2 分账回调区（验签 + 人工队列探针） | ✅ 已联调通过 |
| 40 | `GET /api/v1/admin/warehouses` | `services/geo` | `apps/web` 后台仓库列表区（HQ 鉴权 + 筛选分页） | ✅ 已联调通过 |
| 41 | `POST /api/v1/admin/warehouses` | `services/geo` | `apps/web` 后台新建仓库区（AUDITING 初始态 + 幂等） | ✅ 已联调通过 |
| 42 | `PUT /api/v1/admin/warehouses/{id}/audit` | `services/geo` | `apps/web` 后台入驻审核区（PASS/REJECT + 状态守卫） | ✅ 已联调通过 |
| 43 | `PUT /api/v1/admin/warehouses/{id}/status` | `services/geo` | `apps/web` 后台营业状态区（HQ/仓角色 + 归属校验） | ✅ 已联调通过 |
| 44 | `GET /api/v1/admin/products` | `services/catalog` | `apps/web` 后台商品库列表区（spuId/shelfCode 筛选 + 分页） | ✅ 已联调通过 |
| 45 | `POST /api/v1/admin/products` | `services/catalog` | `apps/web` 后台新增商品区（SPU/SKU 生成 + 套装 + 幂等） | ✅ 已联调通过 |
| 46 | `PUT /api/v1/admin/products/{id}` | `services/catalog` | `apps/web` 后台编辑商品/上下架区（部分更新 + 快照隔离） | ✅ 已联调通过 |
| 47 | `GET /api/v1/admin/orders` | `services/trade` | `apps/web` 后台订单监控列表区（筛选分页 + 仓角色隔离 + 异常标记） | ✅ 已联调通过 |
| 48 | `POST /api/v1/admin/orders/{orderNo}/intervene` | `services/trade` | `apps/web` 异常订单人工干预区（强制取消/退款/重新调度） | ✅ 已联调通过 |
| 49 | `GET /api/v1/admin/dashboard/overview` | `services/trade` | `apps/web` 数据看板总览区（KPI + 清分 + 趋势） | ✅ 已联调通过 |
| 50 | `GET /api/v1/admin/reports/fulfillment` | `services/trade` | `apps/web` 履约报表区（超时率 / 外呼次数 / 运力切换） | ✅ 已联调通过 |
| 51 | `GET /api/v1/admin/audit-logs` | `services/trade` | `apps/web` 操作审计日志区（状态流转 + 后台干预 + 仓角色隔离） | ✅ 已联调通过 |
| 52 | `POST /api/v1/voice-calls` | `services/trade` | `apps/web` 发起语音外呼区（仓库接单超时提醒 + 幂等） | ✅ 已联调通过 |
| 53 | `GET /api/v1/voice-calls/{id}` | `services/trade` | `apps/web` 查询语音外呼结果区（单号/主键 + 仓角色隔离） | ✅ 已联调通过 |
| 54 | `POST /api/v1/notifications` | `services/trade` | `apps/web` 站内信 / 模板消息推送区（模板渲染 + 幂等） | ✅ 已联调通过 |

> 第 54 个验证：无 Token `40101`，CONSUMER/MARKET `40301`，WAREHOUSE 向非自身 userId 推送 `40301`；空 body / 缺 userId 或 template / 非法 channel / 超长 userId 或 params 均 `40001`；HQ 推送 `ORDER_DELIVERING` 渲染 `MSG-... / SENT` 与订单占位符，`SYSTEM_NOTICE + TEMPLATE_MSG`、自定义 title/content、WAREHOUSE 发往自身均成功；重复 `Idempotency-Key` `40903`；落 `t_notification / t_op_log`，接口 51 审计同步显示 `NOTIFICATION`；Vite 代理 200，接口 19/25/44/50/51 回归通过。

> 第 53 个验证：无 Token `40101`，CONSUMER/MARKET `40301`；HQ 按 `VC-...` 单号或数字主键查询返回完整外呼结果（状态、脱敏号码、时长、外呼结果、模板、外呼时间、关联配送单），与接口 52 响应字段一致；WAREHOUSE(W-001) 可查所属仓外呼，WAREHOUSE(W-002) 查非所属仓 `40301`；外呼单号不存在 `40401`，空单号/超长 ID `40001`；经 Vite 代理 52→53 链路 200，接口 19/25/44/50/51 回归通过。

> 第 52 个验证：无 Token `40101`、CONSUMER/MARKET `40301`、WAREHOUSE(W-002) 对非所属仓 `40301`；空 body / 缺必填字段 / 非法手机号 / 非法仓库 ID / 超长模板 / 订单仓库不匹配均 `40001`，仓库或订单不存在 `40401`；HQ 对 901 明文手机号 `13800000001` 返回 `VC-... / 138****0001 / CALLED / 18 秒`，WAREHOUSE(W-001) 对 902 脱敏号码 `138****8888` 返回并关联 `D202612220000902`；重复 `Idempotency-Key` `40903`；落 `t_voice_call / t_op_log / t_delivery_escalation_log`，接口 50 外呼次数与接口 51 审计同步更新；Vite 代理 200，接口 19/25/44/50/51 回归通过。

> 第 51 个验证：无 Token `40101`、CONSUMER/MARKET `40301`；HQ 默认返回 `total=19`（`t_order_status_log`），`page=2&pageSize=5`、`orderNo=O202612220000903`（5 条）正确；WAREHOUSE(W-001) 仅见所属仓订单审计，W-999 为空；`page=0/pageSize=0/pageSize=101/非数字` 均 `40001`；调用接口 48 `FORCE_CANCEL` 后 `t_op_log` 新增后台操作审计记录，列表 `total=21` 且首条为 `O-... / FORCE_CANCEL / HQ:HQ-0001`；Vite 代理 200，接口 19/44/49/50 回归通过。

> 第 50 个验证：无 Token `40101`、CONSUMER/WAREHOUSE/MARKET `40301`；干净种子下 HQ 返回 `totalOrders=6, timeoutRate=0.5, voiceCallCount=0, providerSwitchCount=0, avgAcceptSeconds=30, timeoutOrderCount=3, acceptSampleCount=2`；调用接口 30 触发 `VOICE_CALL`（902）与 `SWITCH_PROVIDER`（904）后，报表实时更新为 `voiceCallCount=1, providerSwitchCount=1, timeoutRate=0.667, timeoutOrderCount=4`；Vite 代理 200，接口 19/25/44/47/49 回归通过。

> 第 48 个验证：无 Token `40101`、CONSUMER/MARKET `40301`、WAREHOUSE(W-002) 干预非所属仓 `40301`；非法 action / 空或超长 reason `40001`、订单不存在 `40401`、状态守卫冲突 `40901`；`RESCHEDULE` 将 904 配送运力由 PAOTUI-A 改派 PAOTUI-B 并写 attempt/escalation 日志，`REFUND` 生成 R 开头退款单并置 REFUNDING，`FORCE_CANCEL` 释放库存预占（available 50 / locked 0）；重复 `Idempotency-Key` `40903`；状态日志与 `t_op_log` 审计落库，接口 47 监控同步更新；Vite 代理 200。
> 第 49 个验证：无 Token `40101`、CONSUMER/WAREHOUSE/MARKET `40301`、days=0/31/abc `40001`；HQ 默认 7 天返回 `orderCount=6, gmv=255.60, avgFulfillMinutes=20.0, onTimeRate=1.0, settlementAmount={warehouse:5.98, market:1.50, hq:22.42}` 与 7 日连续趋势（2026-12-22: 6 单 / 255.60）；days=3 / days=1 趋势窗口正确；Vite 代理 200。

> 第 47 个验证：无 Token `40101`、CONSUMER/MARKET `40301`、WAREHOUSE 查非所属仓 `40301`；HQ 全量 6 笔（含 `statusText/warehouseName/收件人/配送单/退款单/分账比例`）、`status`（含大小写归一）、`warehouseId`、`startTime~endTime`（秒级与日期粒度）、`exceptionOnly`、`page=2&pageSize=2` 均正确；非法 status / page / pageSize / warehouseId / 时间格式 / 时间倒置均 `40001`；WAREHOUSE(W-001) 仅见所属仓、W-999 空列表；接口 30 加价后 904 实时标记「配送超时治理/运力切换」；经 Vite 代理 200，接口 19/25/44 回归通过。

> 第 10 组验证：新建（id 2004 / version 1）、非法多边形与未知仓库 40001、编辑 version 递增、旧 version 40901、删除仍被在途订单覆盖的围栏 40901、逻辑删除、不存在的围栏 40401、CONSUMER 越权 40301。
> 第 11 个验证：`HOME_TOP` 返回 6001/6002（过期 6004 被过滤）、`HOME_MIDDLE` 返回 6003（下线 6005 被过滤）、缺 position 与非法 position 均 40001、免鉴权访问通过。
> 第 12 个验证：全量 6 条、关键词/分类/仓库可售库存（1001 全 6 条、1002 仅 2 条）/价格区间/分页均正确；`stockStatus` 按汇总库存 <20 为 LOW、0 为 OUT_OF_STOCK；minPrice>maxPrice、非法 warehouseId、page=0 均 40001。
> 第 13 个验证：SPU 编码与数字 ID 均返回 SPU-1001 详情及 2 条 bundleItems；单品 bundleItems 为空；SPU-1006 为 LOW；不存在商品 40401；列表接口回归通过。
> 第 14 个验证：未鉴权 40101；SPU/数字 ID/SKU 三种查询均返回正确 available/locked；无库存仓返回 0；缺 warehouseId 与非法 warehouseId 40001；不存在商品 40401；列表/详情免鉴权回归通过。
> 第 15 个验证：未鉴权 40101；差 9.10 时 1001 仓推荐 3 个最接近差额商品、1002 仓仅 1 个；满 29 后 gap=0 且 suggestions 为空；空 items、qty=0、未知 SKU、非法 warehouseId、缺 body 均 40001。
> 第 16 个验证：未鉴权 40101、缺 Idempotency-Key 40001；4 字/20 中文/20 emoji 均返回 saved=true 与正确 length；21 字、空内容、缺 body 均 40001；重复幂等键 40903；凑单接口回归通过。
> 第 17 个验证：未鉴权 40101；满 29 免配送费（1001/1002 仓）、未满 29 配送费 5.00、多 SKU 金额合并正确；库存不足 40902、围栏外无可用仓 40401；qty=0/空 items/缺 lng 或 lat/未知 SKU/缺 body 均 40001；预校验后库存仍 available=50 / locked=0（不锁库存）。
> 第 18 个验证：未鉴权 40101、缺 Idempotency-Key 40001；正常下单固化 PENDING_PAY、payExpireAt(+10min)、snapshotId、20:5:75 分账比例；重复幂等键 HTTP 409 / 40903 且 data 返回已创建订单；库存预占后 40902，多 SKU 部分不足触发事务回滚；停业/未知仓库 40401；地址缺失/贺卡超 20 字/qty=0/空 items/缺 body 均 40001；以 `--o2o.order.pay-timeout-seconds=3` 验证超时自动关单并释放预占库存。开发态以数据库事务 + 条件更新实现原子预占，生产态可替换为 Redis 锁 + Lua。
> 第 19 个验证：未鉴权 40101；按当前用户隔离（其他用户列表为空）、按 created_at/id 倒序返回 OrderData 全字段（含 snapshotId 与 20:5:75 分账比例）；status 枚举筛选（COMPLETED 空列表）、分页 page=2&pageSize=1 正确；非法 status、page=0、pageSize=101 均 40001。
> 第 20 个验证：未鉴权 40101；本人订单返回 statusText、金额、warehouseId、snapshotId/分账比例、地址/贺卡快照与 t_order_item 明细；其他用户查看与不存在订单号均 40401；顺带修正公共层 `NoResourceFoundException` 映射为 40401（原为 50001）。
> 第 21 个验证：未鉴权 40101；channel 必须为 WECHAT_PAY（缺失/非法 40001）；正常发起返回 payNo 与 6 项小程序支付参数（开发态 mock 签名），重复发起同订单返回同一支付单；他人订单/不存在订单 40401；以 `--o2o.order.pay-timeout-seconds=3` 验证超时订单返回 41001 且自动关单释放预占库存。
> 第 22 个验证：未鉴权 40101；他人订单/不存在订单 40401；仅 PENDING_PAY/WAIT_ACCEPT 可取消，正常取消返回 `{orderNo,status:CANCELLED,released:true}`，事务内原子释放库存预占并关闭 INIT 支付单；重复取消及取消后发起支付均 40901；超时订单取消返回 41001；取消后原预占 SKU 可再次全额下单。
> 第 23 个验证：主 SQL 与 trade H2 新增 `t_refund` 与 3 笔支付后样例订单（WAIT_ACCEPT×2、COMPLETED×1）；未鉴权 40101；缺 reason / 金额越界或非数字 / 凭证 >9 张均 40001；他人订单与不存在订单 40401；PENDING_PAY 与重复退款均 40901；全额、部分（10.00）、已完成订单退款成功返回 refundNo 并置订单 REFUNDING；可选 Idempotency-Key 重复命中 40903。
> 第 24 个验证：`Role` 新增 RIDER，`@RequireRole({CONSUMER,RIDER})` 拦截 HQ（40301）；未鉴权 40101；他人订单与不存在订单 40401；PENDING_PAY / WAIT_ACCEPT 均 40901；骑手签收 DELIVERING 样例 904 返回 `COMPLETED/settlementTriggered:true/ledgerCount:3`，按 20:5:75 快照生成清分记账并排期 24h 后自动分账；重复签收幂等成功。
> 第 25 个验证：主 SQL 与 trade H2 新增 `t_order_status_log`（审计表）及 901–904 样例流转日志；`@RequireRole(HQ)` 拦截 C 端 40301、未鉴权 40101、不存在订单 40401；HQ 查询 903/904/901 分别返回 5/4/2 条按时间正序记录（含 fromStatus/toStatus/operator/remark/createdAt）；实时下单、取消、退款、骑手签收均在同一事务内落库对应流转记录；经 Vite 代理 200。
> 第 26 个验证：主 SQL 与 trade H2 新增 `t_callback_log` / `t_delivery` 并对齐 `t_order.paid_at`；8 项全通过——合法 SUCCESS 回调返回固定 `{code:0,message:"success"}`、订单置 WAIT_ACCEPT、生成配送单 `D...` 并追加状态机日志；重复回调固定成功且不重复处理；错误签名、过期时间戳（>5min）、金额不一致均固定成功且不影响订单状态（异常落 `t_callback_log`）；金额不一致不占幂等键，后续正确金额回调可成功；FAIL 回调置支付单 FAILED、订单保持 PENDING_PAY；经 Vite 代理 200。

### 接口 25 实现要点

- **审计表与写入器**：`t_order_status_log` 记录 `from_status / to_status / operator / remark / created_at`；`StatusLogRecorder` 在下单、超时关单、取消、退款、确认签收的状态变更事务内同步写入，保证审计与状态一致。
- **查询接口**：`StatusLogController`（`@RequireRole(Role.HQ)`）与 `StatusLogService` 按 `created_at, id` 正序返回 `total + list`；订单不存在返回 40401。
- **前端**：`apps/web` 新增「订单状态机流转日志」区，HQ/CONSUMER 身份切换、5 个快捷场景与原始响应展示。

### 接口 26 实现要点

- **验签公共化**：`shared/common` 新增 `CallbackSignUtil`（HMAC-SHA256，`timestamp\n payNo\n orderNo\n result\n amount`），5 分钟时间窗 + `MessageDigest.isEqual` 常量时间比较；密钥由 `o2o.callback.secret` 配置（开发态默认 `o2o-dev-callback-secret`）。`ApiResponse.success()` 提供三方固定成功响应 `{code:0,message:"success"}`。
- **回调处理**：`PaymentCallbackController` 免鉴权（`/api/v1/callbacks/` 已在 AuthFilter 白名单）；`PaymentCallbackService` 负责验签、字段校验与 `t_callback_log` 幂等认领（`uk_callback_idem`），`PaymentCallbackApplyService` 在事务内比对支付单与订单快照金额，SUCCESS 推进 `PENDING_PAY → WAIT_ACCEPT`、更新支付单、下发 `t_delivery` 配送单并写状态机日志；FAIL 关闭支付单。异常/验签失败落库并告警，始终返回固定成功响应，避免三方无限重试；`AMOUNT_MISMATCH` 释放幂等键以便正确金额重试。
- **开发态签名助手**：identity `/mock/callback-sign` 生成合法 `X-Sign` / `X-Timestamp`（`o2o.mock.enabled=false` 关闭）；Vite 将 `/api/v1/callbacks` 分流到 8084、`/mock` 保持 8081。
- **前端**：`apps/web` 新增「支付结果回调」免登录调试区，支持一键造单并回调、重复回调、错误签名、过期时间戳、金额不一致与 FAIL 六个场景，并展示回调后订单详情与状态日志。

### 接口 27 实现要点

- **退款回调验签**：`CallbackSignUtil.signRefund / verifyRefund` 在 canonical 中加入 `REFUND` 类型前缀（`timestamp\n REFUND\n refundNo\n orderNo\n result\n amount`），与支付回调签名隔离，防止跨类型重放；identity `/mock/refund-callback-sign` 为开发态签名助手。
- **退款状态与分账回退**：`RefundCallbackService` 负责验签、5 分钟时间窗、`REFUND:refundNo:result` 幂等认领与异常落库；`RefundCallbackApplyService` 事务内校验退款单与金额，SUCCESS 时更新 `t_refund/t_order` 为 `REFUNDED`、按 `t_order_snapshot` 的 20:5:75 快照比例生成 `t_profit_share_rollback` 回退明细并将 `t_profit_share/t_settlement_ledger` 置 `ROLLBACKED`；FAIL 时置 `REFUND_FAILED` 并按是否已有清分记账恢复订单为 `COMPLETED` 或 `WAIT_ACCEPT`。
- **前端**：`apps/web` 新增「退款结果回调」免登录调试区，含一键合法回调（优先样例 905，自动触发 3 笔分账回退）、重复回调、错误签名、过期时间戳、金额不一致、支付签名跨类型重放与 FAIL 七个场景。

> 第 27 个验证：错误签名、过期时间戳、支付签名跨类型重放、金额不一致均固定返回 `{code:0,message:"success"}` 且订单保持 `REFUNDING`；合法 SUCCESS 样例 905 订单与退款单置 `REFUNDED`，按快照比例生成 3 笔分账回退（`RB...01`，5.98 / 1.50 / 22.42）并冲销清分记账，状态日志追加「V2 分账回退 3 笔」；重复回调日志不重复；FAIL 回调将新申请退款置 `REFUND_FAILED` 并恢复订单 `WAIT_ACCEPT`；经 Vite 代理 200，支付回调回归通过。

### 接口 28 实现要点

- **运力路由与重试切换**：`DeliveryCreateService` 未指定 `provider` 时按 `PAOTUI-A → PAOTUI-B` 路由，单运力连续失败自动重试（`o2o.delivery.max-attempts-per-provider=2`）后切备用运力；全部失败抛 50002（HTTP 503）。开发态可通过 `X-Mock-Fail-Provider`（PRIMARY / ALL / 指定运力）或 `o2o.delivery.fail-provider` 注入失败。
- **发单幂等与审计**：同一订单已有有效配送单时直接返回原单；ETA 与运费按取送坐标 Haversine 距离估算；每次发单尝试写入 `t_delivery_attempt`，支付回调自动下发的配送单统一使用 `PAOTUI-A` 以保持路由一致。
- **前端**：`apps/web` 新增「创建三方跑腿配送单」调试区（内部/后台 HQ 鉴权、地址 JSON、运力/失败注入/身份切换、6 个快捷场景）；Vite 将 `/api/v1/deliveries` 分流到 8084。

> 第 28 个验证：未鉴权 40101、CONSUMER 越权 40301、缺参/非法 provider 40001、不存在订单 40401、PENDING_PAY 订单 40901；正常发单返回 `PAOTUI-A / WAIT_ACCEPT / attempts:1`，重复发单幂等返回同一 deliveryNo；主运力失败注入切 `PAOTUI-B` 且 `attempts:3, switched:true`；全部失败与指定运力失败均返回 503 / 50002；经 Vite 代理 200，支付回调自动发单回归通过。

### 接口 29 实现要点

- **数据模型**：`t_delivery` 补 `rider_name / rider_phone / eta_at`，下单与支付回调发单时同步写入预计送达时间；主 SQL 与 trade H2 新增 3 条演示配送单（904 配送中、902 待接单、903 已签收含历史轨迹）。
- **轨迹与倒计时**：`DeliveryTrackService` 按订单 `user_id` 隔离查询，优先解析 `track_json`，开发态无回调轨迹时按 ETA 倒计时沿取送路线动态插值生成 4 个打点；`remainMinutes` 由 `eta_at` 与当前时间实时计算，签收/取消后归零。
- **前端**：`apps/web` 新增「骑手实时轨迹与送达倒计时」调试区（C 端/HQ 身份切换、5 个快捷场景、当前坐标与轨迹点清单、原始响应）。

> 第 29 个验证：未鉴权 40101、HQ 越权 40301、不存在配送单与他人订单 40401；样例 904 返回 `DELIVERING / 李骑手 / 138****5678 / remainMinutes:12 / 4` 个动态打点且当前坐标与末点一致；902 返回 `WAIT_ACCEPT / 0` 个轨迹点 / 28 分钟；903 返回 `SIGNED / remainMinutes:0 / 3` 个历史轨迹点；新建配送单可立即查询对应倒计时；经 Vite 代理 200，发单回归通过。

### 接口 30 实现要点

- **配置中心阈值**：`o2o.delivery.tip` 定义单次加价区间（¥0.01–¥5.00）与单笔配送单累计上限（¥20.00），`amount` 由超时治理任务从配置中心下发；服务端校验正数、最多两位小数与区间边界，违规返 40001。
- **内部鉴权与状态机**：`@RequireRole(Role.HQ)`，仅 `CREATED / WAIT_ACCEPT / ACCEPTED / PICKING / WAIT_PICKUP / DELIVERING` 可加价，已签收/取消返 40901；不存在配送单返 40401。
- **持久化幂等与审计**：`IdempotencyFilter` 将 `/tip` 放行给业务层，由 `t_delivery_tip_log.idempotency_key` 唯一约束实现重复调用成功返回且不重复累加；事务内累加 `t_delivery.tip_amount` 并写审计流水，响应固定 `{code:0,message:"success"}`。
- **前端**：`apps/web` 新增「发单超时自动小额加价」调试区（HQ/C 端/无 Token 身份、9 个快捷场景、批量触发累计上限与幂等重放）。

> 第 30 个验证：未鉴权 40101、CONSUMER 越权 40301、不存在配送单 40401、已签收 40901、缺参/非法金额/超单次上限/零金额 40001；正常加价 ¥2.00 与同 key 重复均 200，连续 ¥5.00 加价 3 次至累计 ¥17.00、第 4 次触发 40901（证明幂等未重复累加）；经 Vite 代理 200，轨迹查询与发单回归通过。

### 接口 31 实现要点

- **动作与原因组合**：`@RequireRole(Role.HQ)`；按框架 §6.4 校验 `WAREHOUSE_TIMEOUT → VOICE_CALL`、`RIDER_TIMEOUT → ADD_TIP / SWITCH_PROVIDER`，非法枚举或组合不匹配返 40001，不存在配送单 40401，已签收/取消 40901。
- **三类治理动作**：`VOICE_CALL` 模拟语音外呼（`o2o.delivery.escalation.voice-call-enabled`，结果 `MOCK_DIALED`）；`ADD_TIP` 复用 `DeliveryTipService`，金额取配置中心 `o2o.delivery.escalation.tip-amount`（默认 ¥2.00）并受累计上限约束；`SWITCH_PROVIDER` 按 `PAOTUI-A → PAOTUI-B` 切换，更新 `t_delivery.provider / attempts`、写 `t_delivery_attempt`，无备用运力返 40901，开发态 `X-Mock-Fail-Provider` 可注入备用运力失败返 50002。
- **幂等与审计**：`IdempotencyFilter` 放行 `/escalate` 交业务层基于 `t_delivery_escalation_log.idempotency_key` 持久化幂等，重复调用返回成功且不重复执行动作；响应固定 `{code:0,message:"success"}`。
- **前端**：`apps/web` 新增「聚合配送超时治理」调试区（动作/原因/身份/幂等键/失败注入，12 个快捷场景）。

> 第 31 个验证：未鉴权 40101、CONSUMER 越权 40301、非法 action/reason/组合/缺 body 40001、不存在 40401、已签收 40901；VOICE_CALL 正常与同键重放均 200（日志确认仅外呼一次）；ADD_TIP 200（¥2.00 累加）；切换备用运力注入 PAOTUI-B 失败 50002、正常切换 A→B 200、再切 40901；经 Vite 代理 200，接口 30/29 回归通过。

### 接口 32 实现要点

- **独立回调验签**：`CallbackSignUtil.signDelivery / verifyDelivery` 在 canonical 中加入 `DELIVERY` 类型前缀（`timestamp\nDELIVERY\ndeliveryNo\nstatus\noccurredAt\nlng\nlat`），与支付/退款回调签名隔离，5 分钟时间窗 + 常量时间比较；identity `/mock/delivery-callback-sign` 为开发态签名助手。
- **幂等与异常兜底**：`DeliveryCallbackService` 以 `DELIVERY:deliveryNo:status:occurredAt:lng:lat` 认领 `t_callback_log` 幂等键，验签失败/重复回调/业务异常均落库告警并返回固定 `{code:0,message:"success"}`，避免三方无限重试。
- **配送状态机与轨迹**：`DeliveryCallbackApplyService` 按 `WAIT_ACCEPT→ACCEPTED→PICKED→DELIVERING→SIGNED`（或 `CANCELLED`）推进，追加轨迹点到 `t_delivery.track_json`，ACCEPTED 时补齐开发态骑手信息；`SIGNED` 复用 `ConfirmReceiptService.completeFromCallback` 驱动订单至 `COMPLETED` 并按快照 20:5:75 触发清分与状态机日志。
- **前端**：`apps/web` 新增「配送状态与轨迹回调」免登录调试区（12 个快捷场景，含一键全链路 ACCEPTED→SIGNED、幂等重放、错误签名/过期时间戳/支付签名跨类型重放）。

> 第 32 个验证：错误签名/过期时间戳/支付签名跨类型重放均 `INVALID_SIGN / TIMESTAMP_EXPIRED`，非法状态与空 body 均 `INVALID_BODY`，重复回调幂等忽略；902 全链路 ACCEPTED→PICKED→DELIVERING→SIGNED 后轨迹 4 点、骑手 `骑手师傅 / 138****5678`、订单 `COMPLETED` 且状态日志新增 `WAIT_ACCEPT→COMPLETED / RIDER`；状态冲突与不存在配送单被忽略且未污染 903/904；经 Vite 代理 200，接口 24 确认签收回归通过（ledgerCount=3）。

### 接口 33 实现要点

- **快照比例只读查询**：`SettlementLedgerService` 读取 `t_settlement_ledger`（均由下单固化的 `t_order_snapshot.split_ratio_json` 20:5:75 生成），返回 `total + list`（`orderNo / partyType / partyId / ratio / amount / status / period / createdAt`），历史流水不随规则调整变化。
- **多维筛选与分页校验**：`@RequireRole(Role.HQ)`；支持 `partyType`（WAREHOUSE/MARKET/HQ）、`partyId`、`periodStart / periodEnd`（`yyyy-MM` 账期区间）与 `page / pageSize`（默认 1/20，最大 100），非法枚举、账期格式、区间倒置与分页越界均返 `40001`。
- **前端与代理**：`vite.config.js` 增加 `/api/v1/settlements` → 8084 分流；`apps/web` 新增「清分流水明细」调试区（13 个快捷场景，含身份越权、参数校验、分页与账期筛选）。

> 第 33 个验证：无 Token `40101`、CONSUMER `40301`；非法 partyType / 非法账期 / 账期倒置 / pageSize=101 / page=0 均 `40001`；全量、三类主体、partyId、账期、分页（page=1/2, pageSize=2）与直连 8084 均 200；退款回调冲销 905 后 3 条流水呈 `ROLLBACKED`，配送回调 SIGNED 驱动 902 新增 3 条 `LEDGERED`（20:5:75 = 13.60 / 3.40 / 51.00），混合查询 total=6；经 Vite 代理 200，接口 29 轨迹与接口 25 状态日志回归通过。

### 接口 34 实现要点

- **多维实时聚合**：`SettlementSummaryService` 对 `t_settlement_ledger` 按 `party_type / period / status` 分组统计，返回 `totalCount / orderCount / totalAmount / ledgeredAmount / rollbackedAmount` 及 `byParty`（固定 WAREHOUSE/MARKET/HQ 顺序）与 `byPeriod`（账期倒序）两组明细。
- **筛选与校验**：`@RequireRole(Role.HQ)`；支持 `period`（`yyyy-MM`）、`partyType`、`partyId`、`status` 组合筛选，非法枚举或账期格式返 `40001`。
- **前端**：`apps/web` 新增「清分汇总统计」调试区（12 个快捷场景，含仅有效记账/仅冲销/越权与参数校验）。

> 第 34 个验证：无 Token `40101`、CONSUMER `40301`、非法 period/partyType/status 均 `40001`；全量、单账期、三类主体、partyId、状态筛选、无匹配账期与直连 8084 均 200；退款回调冲销 905 后 `ledgered=0.00 / rollbacked=29.90`，配送回调 SIGNED 驱动 902 清分后混合汇总 `totalCount=6 / orderCount=2 / ledgered=68.00 / rollbacked=29.90`，byParty 为 `19.58 / 4.90 / 73.42`；经 Vite 代理 200，接口 33 流水与接口 29 轨迹回归通过。

### 接口 35 实现要点

- **周期主体聚合**：`SettlementStatementService` 对 `t_settlement_ledger` 按 `period + party_type + party_id` 分组生成对账单，稳定单号 `ST-{yyyyMM}-{partyId}`；返回 `orderCount / itemCount / grossAmount / ledgeredAmount / rollbackedAmount / netAmount / status`，含退款冲销的主体标 `ADJUSTED`。
- **筛选与分页**：`@RequireRole(Role.HQ)`；支持 `period`（`yyyy-MM`）、`partyId`、`page / pageSize`（1–100），非法账期或分页越界返 `40001`。
- **前端**：`apps/web` 新增「多方对账单列表」调试区（9 个快捷场景，含冲销调整单状态展示）。

> 第 35 个验证：无 Token `40101`、CONSUMER `40301`、非法 period / pageSize=101 / page=0 均 `40001`；全量、账期、partyId、分页（page=1/2, pageSize=2）、无匹配账期与直连 8084 均 200；退款冲销 905 后三份对账单 `ledgered=0.00 / rollbacked=5.98,1.50,22.42 / ADJUSTED`，配送回调驱动 902 清分后混合对账单 `WH-1001 gross=19.58 / net=7.62`、`MKT-001 gross=4.90 / net=1.90`、`HQ-001 gross=73.42 / net=28.58`；经 Vite 代理 200，接口 34/33/29 回归通过。

> 第 36 个验证：无 Token `40101`（含下载）、CONSUMER `40301`、空 body / 缺 period / 非法 period / 非法 format 均 `40001`、不存在任务 `40401`、未完成任务下载 `40901`；提交返回 `taskId + PROCESSING`，后台异步生成 CSV（UTF-8 BOM，4 行含表头）或原生 `.xlsx`（5 个 OOXML zip 条目，zipfile 校验通过），落 `IN_APP` 消息通知与下载链接；`partyId=WH-1001` 仅 1 条，同幂等键重放返回同一 `taskId`；退款冲销 + 配送回调 SIGNED 后新导出 3 条全为 `ADJUSTED`（净额 7.62 / 1.90 / 28.58）；经 Vite 代理与直连 8084 均 200，接口 35/34/33/29 回归通过。

> 第 37/38 个验证：execute 无 Token `40101`、CONSUMER `40301`、缺 Idempotency-Key / 空 body `40001`、不存在订单 `40401`、未签收 / 无分账排期 / 未到 24h `40901`、注入三方失败 `503 / 50002`；签收 904 生成 24h 排期后以 `X-Mock-Skip-Delay: true` 执行返回 `shareNo=PS-...` 与 2 笔二级商户 receivers（`MCH-WH-1001 5.98` / `MCH-MKT-001 1.50`），同键、换键、Vite 代理与直连 8084 均返回同一分账单号。rollback 无 Token `40101`、CONSUMER `40301`、缺参 `40001`、退款单不存在 / 订单不匹配 `40401`、注入失败 `503 / 50002`；905 与已分账 904（退款单 `R202612221747180001`）回退均返回固定 `{code:0,message:"success"}`，按快照比例生成回退明细并冲销 `t_profit_share` / `t_settlement_ledger` 为 `ROLLBACKED`，重复回退幂等；接口 36/35/34/33/29 回归通过。

### 接口 39 实现要点

- **独立验签**：`CallbackSignUtil.signProfitShare / verifyProfitShare` 在 canonical 中加入 `PROFIT_SHARE` 类型前缀与接收方摘要（`timestamp\nPROFIT_SHARE\nshareNo\norderNo\nresult\nreceiversDigest`，digest 为 `partyType|merchantId|amount` 按序逗号连接），与支付/退款/配送回调签名隔离，5 分钟时间窗 + 常量时间比较；identity `/mock/profit-share-callback-sign` 为开发态签名助手。
- **固定响应与幂等**：`ProfitShareCallbackController` 免鉴权，验签失败 / 重复回调 / 处理异常均返回固定 `{code:0,message:"success"}`；`ProfitShareCallbackService` 以 `PROFIT_SHARE:shareNo:orderNo:result:receiversDigest` 作 `t_callback_log.uk_callback_idem` 幂等键，金额不一致 / 业务单不存在时释放幂等键便于重试。
- **状态更新**：`ProfitShareCallbackApplyService` 按 `PS-` 分账单或 `RB` 回退单分流；SUCCESS 更新 `t_profit_share`（含 `callback_status/at/raw`）、`t_profit_share_execution` 与 `t_settlement_ledger`（支持 FAIL 后人工重试成功恢复为 `SHARED/LEDGERED`）；FAIL 将分账单与清分流水置 `FAILED`，或回退明细置 `FAILED`。
- **告警与人工队列**：所有 FAIL、金额不一致与业务单不存在均写 `t_manual_review_queue`（PENDING）与 `t_alert_message`（IN_APP 站内告警）；开发态只读探针 `/mock/profit-share-callback-state` 供前端查看分账单、清分流水、回调日志与人工队列。
- **前端**：`apps/web` 新增接口 39 调试区（9 个验证场景 + 三列探针），自动从最近执行单/回退单提取 shareNo 与 receivers 构造合法签名；Vite 将 `/api/mock/profit-share-callback-state` 分流到 8084 并 rewrite 去掉 `/api` 前缀。

> 第 39 个验证：伪造签名 `INVALID_SIGN`、过期时间戳 `TIMESTAMP_EXPIRED`、金额不一致 `AMOUNT_MISMATCH`（释放幂等键）、业务单不存在 `SHARE_NOT_FOUND`（入人工队列）均返回固定 success 并落 `t_callback_log.IGNORED`；FAIL 回调使分账单/执行单/清分流水置 `FAILED` 并落 `t_manual_review_queue` 与 `t_alert_message`；随后 SUCCESS 回调恢复 `SHARED/LEDGERED/SUCCESS`，同签名重复回调幂等忽略；回退分支 `RB` 的 SUCCESS / FAIL 回调分别标记 `PROFIT_SHARE_ROLLBACK_SUCCESS` 与 `ROLLBACK_FAIL_MANUAL_REVIEW`；接口 33/34/35/37/38 回归通过。

### 启动

```bash
# 全量构建
cd o2o-platform
mvn -q clean package -DskipTests

# 后端 identity（8081，默认 H2）
java -jar services/identity/target/identity-1.0.0-SNAPSHOT.jar

# 后端 geo（8082，位置与选仓域）
java -jar services/geo/target/geo-1.0.0-SNAPSHOT.jar

# 后端 catalog（8083，商品与营销域）
java -jar services/catalog/target/catalog-1.0.0-SNAPSHOT.jar

# 后端 trade（8084，交易核心域）
java -jar services/trade/target/trade-1.0.0-SNAPSHOT.jar

# MySQL profile（可选，identity / geo / catalog / trade 均支持）
# java -jar ... --spring.profiles.active=mysql \
#   --O2O_DB_URL=jdbc:mysql://localhost:3306/o2o_platform \
#   --O2O_DB_USER=root --O2O_DB_PASSWORD=xxx

# 前端（5173，按路径分流代理）
cd apps/web && npm install && npm run dev
# /api/v1/geo、/api/v1/warehouses、/api/v1/fences → 8082
# /api/v1/banners、/api/v1/products、/api/v1/cart、/api/v1/greeting-cards → 8083
# /api/v1/orders → 8084
# 其余 /api、/mock → 8081
# 浏览器打开 http://localhost:5173
```

### 接口 01 实现要点

- **微信适配器**：`WxAuthClient` 接口 + `MockWxAuthClient`（默认，按 code 确定性派生 openid）/ `RealWxAuthClient`（`o2o.wx.mock=false` 启用，真实 jscode2session）。
- **首次建档**：按 openid 查 `t_user`，不存在则插入；同 code 重复登录返回 `isNewUser=false`。
- **静默归因**：携带 `referrerId` 时写 `t_referral`，首次绑定终身有效、重复不覆盖。
- **JWT**：有效期 7 天（`expiresIn=604800`），角色 CONSUMER。
- **幂等**：前端 axios 拦截器自动注入 `Idempotency-Key`，后端强制校验。
- **双 profile**：默认 H2 内存库开箱即跑；`mysql` profile 直连 `infra/sql/schema.sql` 建好的库。

### 联调验证结果

- 首次登录：`isNewUser=true`、`userId=U202612220001`、`expiresIn=604800`
- 重复登录：`isNewUser=false`
- 缺 code → 40001；缺幂等键 → 40001；经 Vite 代理调用返回 200

### 接口 02 实现要点与契约差异

- **身份来源**：以 `Authorization: Bearer` 为准；body 的 `refreshToken` 可选，提供时校验其 subject 与当前用户一致（不一致返 403，无效/过期返 40101），防止越权换票。
- **⚠️ 契约差异（需甲方确认）**：接口文档要求 body 必填 `refreshToken`，但 `wx-login` 响应只返回 `token/expiresIn/userId/isNewUser`，未签发独立 refreshToken。当前实现做了兼容：body 留空时用当前 Bearer token 刷新，保证接口可用。若甲方要求标准 refreshToken 机制，需变更 login 契约并新增 refresh_token 表。
- **鉴权**：已从 `shared/common` 的公开路径白名单中移除 `/api/v1/auth/refresh`，该接口现需鉴权（符合文档标注）。
- **一致性**：refresh 返回的 `userId` 与 login 同为展示格式 `UyyyyMMdd####`，有效期同为 7 天。

### 接口 02 联调验证结果

- 仅 Bearer + 空 body → 200，签发新 token
- Bearer + 一致的 refreshToken → 200
- 无 Bearer → 40101
- 无效 refreshToken → 40101
- 经 Vite 代理调用 → 200

### 接口 03 实现要点

- **身份来源**：从 JWT subject 取内部 ID 查 `t_user` / `t_referral`，与展示格式 userId 解耦。
- **脱敏**：`openid` 保留前 4 后 3 位，中间 `***`（如 `oMOC***e66`）；`nickname` 建档时即脱敏存储。
- **归因**：未绑定用户 `referrerId` / `bindTime` 返回 `null`；已绑定返回首次绑定值与秒级时间（`yyyy-MM-dd HH:mm:ss`）。
- **前端**：登录或刷新成功后自动拉取档案，提供「刷新档案」按钮，原始响应区可查看完整报文。

### 接口 03 联调验证结果

- 已绑定归因用户 → 200，返回 referrerId 与 bindTime
- 未绑定归因用户 → 200，referrerId / bindTime 为 null
- 无 token → 40101
- 经 Vite 代理调用 → 200

### 接口 04 实现要点

- **首次终身有效**：依赖 `t_referral.user_id` 唯一约束；首次 `firstBind=true`，写入 `source` 与 `bind_time`。
- **幂等不覆盖**：重复绑定（含传入不同 referrerId）返回原绑定关系，`firstBind=false`，不抛 40903，符合接口文档 note。
- **并发安全**：捕获唯一键冲突后回读已落库关系，按幂等返回，避免并发首绑误报 500。
- **source**：可选，枚举 `SOLAR_CODE / POSTER / SHARE`，留空默认 `SOLAR_CODE`；非法值返回 40001。
- **前端**：绑定成功后自动刷新档案区，可直观看到 referrerId 变化；原始响应区展示完整报文。

### 接口 04 联调验证结果

- 首次绑定 → 200，`bound=true / firstBind=true / referrerId=WH-003`
- 重复绑定相同码 → 200，`firstBind=false`，时间不变
- 重复绑定不同码 → 200，仍返回 `WH-003`（未覆盖）
- 绑定后 `/users/me` → referrerId 同步为 `WH-003`
- 缺 referrerId → 40001；非法 source → 40001；无 token → 40101
- 幂等键重复 → 40903；经 Vite 代理调用 → 200

### 接口 05 实现要点

- **真实合成**：`PosterGenerator` 用 Java2D 绘制 600×900 PNG 海报，ZXing 生成可扫描二维码，内容为本用户展示 ID（`referrerId=U202612220001`）。
- **CDN 可替换**：海报落盘 `./data/posters/{yyyyMMdd}/`，通过 `/posters/**` 静态映射提供；`o2o.poster.base-url` 可一键切到生产 CDN，配置见 `application.yml`。
- **场景文案**：HOME / PRODUCT / GIFT 各有独立标题与副标题，传入 `productId` 时海报展示商品编号。
- **修复记录**：联调发现 `AuthFilter` 白名单误将 `/api/v1/referral/poster` 列为公开路径（与接口文档「需鉴权」冲突），导致 `qrScene=referrerId=null`；同时 `/posters/**` 未放行导致图片 401。已移除前者并加入后者，复测通过。

### 接口 05 联调验证结果

- HOME / PRODUCT / GIFT 三种场景 → 200，`expireIn=86400`，`qrScene=referrerId=U202612220001`
- 图片 URL → 200，`image/png`，37980 bytes；视觉检查中文与二维码渲染正常
- 无 token → 40101；缺 scene → 40001；非法 scene → 40001
- 幂等键重复 → 40903；经 Vite 代理调用 → 200

### 接口 06 实现要点

- **新服务模块**：按总体框架域划分新建 `services/geo`（8082）承载「位置与选仓」域，接入 parent pom；前端 Vite 按路径前缀分流到 8082 / 8081。
- **地理编码适配器**：`GeoClient` 接口 + `MockGeoClient`（按与 `t_warehouse` / `t_fence` 初始化数据对齐的深圳地标就近匹配，并按坐标确定性生成门牌号）；生产可替换为腾讯位置服务 / 高德实现。
- **鉴权校正**：从 `AuthFilter.PUBLIC_PREFIXES` 移除 `/api/v1/geo/reverse`，按接口文档执行「C 端 · 需鉴权」。
- **公共异常补强**：`GlobalExceptionHandler` 新增 `MissingServletRequestParameterException` / `ConstraintViolationException` 处理，避免缺 query 参数或越界经纬度误报 50001。

### 接口 06 联调验证结果

- 南山（113.95, 22.54）/ 福田（114.06, 22.55）/ 罗湖（114.13, 22.548）→ 200，返回对应 district、address 与原始 location
- 经 Vite 代理转发至 8082 → 200；identity 原有接口回归正常
- 缺 lat → 40001；非法经度 200 → 40001；无 token → 40101

### 接口 07 实现要点

- **三重过滤**（`WarehouseRouteService`）：
  1. 围栏覆盖：读取 `t_fence.polygon_json`，用射线法判断用户坐标是否落在任一启用多边形内；
  2. 营业中：SQL 预过滤 `status='ONLINE' AND audit_result='PASS'`，再校验 `business_hours` 时段（支持跨夜）；
  3. 库存：请求 `skuIds` 全部在 `t_inventory.available > 0` 中才算命中，部分缺货同样排除。
- **择优与计算**：按 Haversine 距离升序取最优仓，并校验不超过 `radius`；`etaMinutes` 基于距离估算，`etaText` 向上取整到 10 分钟，`supportedSkus` 返回该仓全部可售 SKU。
- **数据层**：`services/geo` 接入 JDBC，`schema-geo.sql` 与 `infra/sql/schema.sql` 的仓库/围栏/库存初始化数据对齐；`mysql` profile 可直连同一库。
- **鉴权校正**：从 `AuthFilter.PUBLIC_PREFIXES` 移除 `/api/v1/warehouses/route` 与 `/api/v1/warehouses/nearby`。
- **失败语义**：无匹配仓库统一返回 `40401 NO_AVAILABLE_WAREHOUSE`，前端展示「暂不在服务范围」。

### 接口 07 联调验证结果

- 南山全品类 / 福田可用 → 200，分别命中 `1001` / `1002`，返回距离、ETA、supportedSkus、运费与免运门槛
- 非零距离验证：南山偏移坐标 `distanceKm=1.2`、`etaMinutes=21`；福田偏移坐标 `2.3km` / `30min`
- 罗湖 BUSY 仓 / 库存不足 / 部分 SKU 缺货 / 围栏外 → 均返回 `40401 NO_AVAILABLE_WAREHOUSE`
- 缺 skuIds → 40001；无 token → 40101；经 Vite 代理 → 200；既有接口回归正常

### 接口 08 实现要点

- **列表语义**：`NearbyWarehouseService` 真实查 `t_warehouse`，复用 `WarehouseRouteService` 的 Haversine 距离与营业时段计算，按精确距离升序返回半径内仓库；`radius` 默认 3000 米（有效区间 100–50000）。
- **含营业状态**：保留 `ONLINE` 与 `BUSY` 仓（供定位栏切换展示），排除 `OFFLINE` / 未审核 / 已删除；每项返回 `status`、`businessHours`、`isOpen`、`available`（`ONLINE && isOpen` 才为 true），以及 `district`（取自 `t_fence`）。
- **不过滤围栏与库存**：与 `route` 不同，附近列表只按距离筛选；无匹配仓库返回 `total=0, list=[]`，不抛 40401。
- **鉴权校正**：从 `AuthFilter.PUBLIC_PREFIXES` 移除 `/api/v1/warehouses/nearby`。

### 接口 08 联调验证结果

- 南山默认 3km → 200，`total=1`，命中 `1001`（`available=true`）
- 全市 25km → 200，`total=3`，按 0.0 / 11.4 / 18.5 km 升序，`1003` 标注 `BUSY · available=false`
- 罗湖 3km → 200，仅 `1003` 且 `available=false`；无仓区域 → 200，`total=0, list=[]`
- 缺 lat / radius=10 → 40001；无 token → 40101；经 Vite 代理 → 200；route / geo/reverse / users/me 回归正常

### 接口 09 实现要点

- **角色鉴权公共化**（`shared/common`）：新增 `@RequireRole(Role...)`、`RoleCheckInterceptor` 与 `CommonWebConfig`，从 `UserContext` 校验角色，非授权角色返回 `40301 FORBIDDEN`（HTTP 403）。后续后台接口只需在 Controller 标注注解，无需重复手写。
- **围栏查询**（`services/geo`）：`FenceService` 查 `t_fence` 并按 `warehouseId` 精确、`district` 模糊筛选，分页 `page` 默认 1（≥1）、`pageSize` 默认 20（1–100）；`polygon_json` 解析为 `List<List<Double>>` 顶点数组，响应对齐 `Fence` schema 与 `total + list`。
- **开发态调试身份**：`services/identity` 新增 `/mock/token?role=HQ&userId=HQ-0001`，签发同密钥 JWT；设 `o2o.mock.enabled=false` 即关闭。`vite.config.js` 追加 `/api/v1/fences` → 8082、`/mock` → 8081。
- **前端**：新增「电子围栏列表」区，HQ 调试身份与 C 端 token 独立存放互不干扰，支持筛选、分页与多边形顶点预览，40301 时展示角色不足提示。

### 接口 09 联调验证结果

- HQ 全部围栏 → 200，`total=3`，3 条围栏均返回 4 顶点多边形、`enabled`、`version`
- `warehouseId=1001` / `district=南山` 筛选 → 200，`total=1`；`page=1&pageSize=2` / `page=2&pageSize=2` → 3 条分 2 页正确
- CONSUMER token 调用 → `40301 FORBIDDEN`（HTTP 403）；无 token → `40101`
- `page=0` / `pageSize=101` → 40001；经 Vite 代理调用 → 200；nearby / route / users/me 回归正常
