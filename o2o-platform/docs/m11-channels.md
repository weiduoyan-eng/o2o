# M11 第三方适配 · v1.11.0

默认使用现有开发 Mock。测试环境将交易服务和地理服务的 `O2O_CHANNELS_MODE` 设为 `sandbox`，给各渠道配置 `O2O_CHANNELS_{CHANNEL}_URL`，可选 `O2O_CHANNELS_{CHANNEL}_TOKEN`。CHANNEL 取 PAYMENT、DELIVERY、MAP、VOICE。URL 使用 HTTPS，本机验收允许 127.0.0.1 的 HTTP。默认单次超时 1500 毫秒，可通过 `O2O_CHANNELS_TIMEOUT_MS` 调整。

业务服务以 POST 发送 JSON，包含 action 和 data，使用 Idempotency-Key，配置了 token 时使用 Bearer。以下字段是桥接响应所需字段。桥接端负责把它们映射到具体第三方沙箱协议。

| 渠道与动作 | 业务输入 | 成功响应 |
|---|---|---|
| payment / prepay | orderNo、payNo、amount（两位小数） | appId、timeStamp、nonceStr、package、signType、paySign |
| delivery / dispatch | orderNo、deliveryNo、provider、details（仓库与地址） | accepted 布尔值 |
| delivery / switch | deliveryNo、fromProvider、toProvider | accepted 布尔值。桥接端确认旧运力已撤回并完成切换 |
| delivery / tip | deliveryNo、amount | accepted 布尔值 |
| map / reverse | lng、lat | district、address |
| voice / dial | orderNo、warehouseId、phone、template | callResult、durationSeconds |

连接错误、请求超时及 502、503、504 最多尝试两次，重试复用同一业务键。桥接端必须在持久化幂等成功记录后返回，收到同键请求返回原结果。配送桥接还应以 deliveryNo 去重并拒绝对仍活跃运力重复发单。只有收到主运力明确拒绝才自动尝试备用运力，超时表示结果待确认。超时耗尽返回 503 / 50003，服务不可用返回 503 / 50002。

支付成功后，配送适配端暂不可用时保留实付与库存确认，订单保持待接单。支付回执的 deliveryCreated 为 false，HQ 可用创建配送接口补发。重复支付回调回放原配送创建标志。地图开启 `O2O_CHANNELS_MAP_FALLBACK=true` 后，查询失败保留原坐标，提示用户手动填写详细地址。沙箱外呼要求完整号码，业务记录和接口响应中脱敏。

Mock 延用 X-Mock-Scenario，分别支持支付、地图、配送等接口的超时或不可用场景。Mock 支付超时后可重新发起，保持原订单。真实服务接口与四类签名回调沿用原路径。

## 验收

在 o2o-platform 运行 `python -X utf8 tests/m11.py`。脚本启动隔离的 MySQL、Redis、测试 HTTP 桥接端和两个交易实例。桥接端模拟支付、外呼已执行但响应丢失，校验同键重试后只有一条本地记录。另验证地图重试后降级、主运力明确拒绝后的备用切换、配送请求超时后的回执与补发。

当前接通的是约定的测试 HTTP 桥接协议和回环验收端。接入真实服务商沙箱需要服务商凭证、桥接部署以及渠道签名与回执联调。本轮未发起真实扣款、跑腿或外呼。主管人工改派等其他内部操作沿用现有开发逻辑。

[OpenAPI 契约](openapi.yaml) · [56 项集成验收矩阵](p4-matrix.md)
