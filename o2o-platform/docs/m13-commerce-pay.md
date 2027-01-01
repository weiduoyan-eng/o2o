# M13 电商收付通沙箱验收 · v1.13.0

## 接口

保留 56 条接口路径。HQ 使用原有 POST /api/v2/profit-share/execute 的三种请求模式。写操作带 UUID 幂等键，渠道结果刷新使用新的请求键。

| 模式 | 请求字段 | 结果 |
|---|---|---|
| 二级商户进件 | orderNo、merchantOnboarding，其中含 partyType 和 applicationRef | 按订单清分主体关联分仓或市场部。PENDING 可用同一申请编号查询，ACTIVE 返回二级商户号，REJECTED 进入人工处理 |
| 分账提交 | orderNo | 商户未激活时拒绝提交。渠道受理返回 SUBMITTED。已提交订单复用执行号 |
| 渠道对账 | orderNo、reconcile=true | 比对执行号、原收款主体、商户号、分账金额、退款单号、回退金额及本地账本，返回 BALANCED 或 MISMATCH |

申请编号引用渠道桥接端已登记的资料。订单号用于查找分账主体。进件接口不采集证件、账户和个人资料。已有申请与商户关系禁止通过接口覆盖，变更或拒绝后重开须人工核验。

## 自动调度和回退

签收事务记录三方清分，并将计划时间设为记录时间加 24 小时。测试渠道默认启用调度，使用 O2O_PROFIT_SHARE_AUTO_ENABLED 显式开关，O2O_PROFIT_SHARE_SCAN_MS 控制间隔，默认 60 秒。每次批量扫描最多 50 单，多实例通过订单锁和唯一执行记录防重。测试渠道忽略 X-Mock-Skip-Delay。渠道受理后等待签名回调，回调的商户、主体、金额按执行记录校验。同一结果重放不重复执行，已确认成功后的失败回调被拒绝。

退款成功回调触发原路分账回退。向桥接端传原支付单、原分账单、原商户和本次退款单。只回退已分给二级商户的部分，未分出的金额按本地清分规则冲正。同一退款单复用回退键。渠道返回的商户与金额必须匹配才能提交本地冲正。若分账还未确认或回退结果未确认，回调可重试。订单仍遵循每单一次成功退款的既有规则。

## 桥接约定

沿用 [M11 HTTP 约定](m11-channels.md)。配置 O2O_CHANNELS_MODE=sandbox、O2O_CHANNELS_SETTLEMENT_URL 和可选的 O2O_CHANNELS_SETTLEMENT_TOKEN。地址使用 HTTPS，本地测试允许回环 HTTP。桥接端以业务键去重，提供可重查的渠道结果，并将真实厂商回执转换为现有签名回调。

| action | data | 响应所需字段 |
|---|---|---|
| onboard | partyId、applicationRef | status、激活时的 merchantId |
| share | orderNo、payNo、shareNo、receivers | accepted |
| return | orderNo、payNo、shareNo、refundNo、receivers | accepted、status=SUCCESS、receivers |
| statement | orderNo、shareNo | shareNo、status、shares、returns，回退时包含 refundNo |

receivers、shares、returns 使用相同的逐项字段 partyType、merchantId 和精确到分的 amount。对账差异由 HQ 核查，查询不修改财务流水。执行端尚无厂商主动对账单拉取定时任务。

## 验收

新库使用全量结构脚本，已有库执行 [M13 增量 SQL](../infra/sql/upgrade-m13.sql)。通过 [M13 自动化](../tests/m13.py) 启动隔离 MySQL、Redis、两个交易实例和回环渠道，验证 PENDING 到 ACTIVE、未达时间拒绝、到期自动提交一次、回调验签与重放、退款原商户回退、渠道及本地账本差异。测试通过调整临时库时间验证到期，不需要实际等待 24 小时。Mock 与 OpenAPI 使用同一路径。

本轮使用电商收付通桥接协议及本机模拟渠道流水。真实微信二级商户资料审批、渠道联调、真实出入账及原始渠道账单签字仍待现场操作。已有商户资料与历史渠道执行记录需现场核对后再启用自动分账。

[OpenAPI 契约](openapi.yaml) · [56 个接口验收矩阵](p4-matrix.md)
