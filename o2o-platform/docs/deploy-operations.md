# 部署与运维手册 · v1.12.0

## 构建和环境

在 o2o-platform 目录使用 JDK 17、Maven、Node.js、Python、MySQL 8 和 Redis。以下示例以 Bash 为例。验收中使用 MySQL 8.4.9 与 Redis 5.0.14.1，目标 Redis 版本须在预发布环境复验。

~~~sh
mvn -B package
npm --prefix apps/web ci
npm --prefix apps/web run build
~~~

归档各服务可执行 JAR、apps/web/dist、OpenAPI 及同一版本的 SQL 和报告。发布前记录提交哈希、包校验值、当前配置版本、数据库备份位置及恢复演练结果。密钥从部署系统注入。

## 数据库与缓存

新库执行 infra/sql/schema.sql。联调空库可追加 infra/sql/demo-data.sql。已有库先查实际结构与部署版本，按顺序执行尚未应用的 upgrade-p4.sql、upgrade-m04.sql、upgrade-m07.sql、upgrade-m10.sql、upgrade-m13.sql。M10 索引迁移前核对订单与清分主体的重复记录。MySQL DDL 会提交，先在恢复出的预发副本验证脚本。应用账号使用业务库读写权限，DDL 使用单独账号。

四个服务用 mysql 配置连接同一个 MySQL 库，设置 O2O_DB_URL、O2O_DB_USER、O2O_DB_PASSWORD。URL 设置 serverTimezone=Asia/Shanghai，JVM 使用相同时间区和同步时钟。生产规模配置需按压测确认。

| 环境变量 | 配置要求 |
|---|---|
| O2O_IDEMPOTENCY_REDIS_ENABLED | 多实例使用 true |
| O2O_IDEMPOTENCY_REDIS_HOST、PORT、PASSWORD、PREFIX | 完整名称均使用 O2O_IDEMPOTENCY_REDIS_ 前缀。各实例共享 Redis 和前缀，各环境隔离 |
| O2O_TRADE_NODE | 每个交易实例独立编号，0 到 1023 |
| O2O_JWT_SECRET、O2O_CALLBACK_SECRET | 每套环境独立密钥。同环境各实例一致 |
| O2O_MOCK_ENABLED、O2O_WX_MOCK | 外部可访问环境关闭 Mock 和调试令牌。正式微信登录配置 O2O_WX_APP_ID、O2O_WX_APP_SECRET |
| O2O_CHANNELS_MODE | 联调环境选 mock 或 sandbox。外部渠道上线需先完成 [M11 渠道验收](m11-channels.md) |
| O2O_POSTER_DIR、O2O_POSTER_BASE_URL、O2O_POSTER_SHARE_URL | 海报目录可持久化，地址须从用户设备可达 |

## 启动与访问

先启动 MySQL 和 Redis，再由进程管理器启动身份、地理、商品及交易服务。命令模板如下，按实例配置文件、JAR 路径和端口替换。

~~~sh
java -Duser.timezone=Asia/Shanghai -jar services/identity/target/identity-1.0.0-SNAPSHOT.jar --spring.profiles.active=mysql --server.address=127.0.0.1 --server.port=8081
~~~

同机默认身份 8081、地理 8082、商品 8083、交易 8084。额外交易实例设置独立端口和节点编号，统一经负载均衡访问。Web 静态文件部署在与 API 同域的 HTTPS 网关。代理使用与 [本地路由](../apps/web/vite.config.js) 相同的业务路径，保持请求方法、请求体与回调头。后端在不同机器时仅暴露给私网网关。

| 代理路径 | 服务 |
|---|---|
| /api/v1/auth、users、referral 和 /posters | 身份 |
| /api/v1/geo、warehouses、fences、admin/warehouses | 地理 |
| /api/v1/banners、products、cart、greeting-cards、admin/products | 商品 |
| /api/v1/orders、deliveries、callbacks、settlements、voice-calls、notifications、其余 admin 和 /api/v2 | 交易 |

验收环境可以用 npm --prefix apps/web run dev。开发调试接口只用于隔离联调。对外入口须验证 /mock/token 不可访问。正式 HQ 与仓库身份签发流程、角色开通和回收由部署方提供并单独验收，当前回归使用隔离环境发放的测试令牌。

## 发布、监控和恢复

1. 先从网关检查 Banner 与商品只读接口，再用合成账号验证登录、下单、支付测试回调和签收。核对 traceId、HTTP 业务码和账务。两个交易节点均需通过探测。
2. 观察网关 5xx、请求耗时、数据库锁等待、Redis 超时、第三方错误码、配送积压和清分差异。用订单号、业务键和 traceId 关联故障日志。保存脱敏证据。
3. 库存异常先暂停相关 SKU 写入，核对 available、locked、预占及订单状态。已签收差异按 M04 流水核查。渠道超时时先查渠道状态，再用原业务键重试。
4. 发布异常时先暂停写流量和调度任务，保留数据库、回调及缓存相关证据。可兼容时恢复上一版服务和 Web 包。结构不兼容时使用演练过的恢复流程，由数据库与财务负责人确认数据回放、渠道账实和恢复点，再开放流量。
5. 每日核对支付成功未配送、超时未关闭、锁定库存、清分差异和导出结果。备份 MySQL 与海报资产，定期在隔离环境恢复检查。Redis 故障时保留现有业务键，恢复后验证数据库回执可重放。

[交付验收](m12-acceptance.md) · [三天试运行](m12-trial.md)
