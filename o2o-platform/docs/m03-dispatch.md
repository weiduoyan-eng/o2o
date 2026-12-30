# M03 配送自动调度 · v1.3.0

交易服务启用定时扫描，复用原有 56 个操作中的第 33 号接口。无需新建表。发单时间取 t_delivery.created_at，以数据库时间计算秒数。追加小费、切换运力和访问接口都不会重置计时。

| 默认触发条件 | 动作 | 持久化结果 |
|---|---|---|
| 待接单满 180 秒 | VOICE_CALL | 使用订单所属仓库的联系电话，生成脱敏外呼记录和审计 |
| 主运力待接单满 180 秒 | ADD_TIP | 追加 2.00 元，受单笔和累计小费上限约束 |
| 主运力待接单满 360 秒 | SWITCH_PROVIDER | PAOTUI-A 切至 PAOTUI-B，增加一次发单尝试 |
| 活跃配送超过 1800 秒仍未送达 | ALERT | 向配置的总部账号写入 DELIVERY_OVERDUE 站内信 |

当前模型只有一个接单事件。订单 WAIT_ACCEPT 且配送 CREATED 或 WAIT_ACCEPT 时视为等待接单。收到 ACCEPTED 后停止外呼、加价和切换，仍允许未送达告警。已取消、签收、完成或进入退款流程的订单不触发自动动作。若需要独立的仓库和骑手计时，应先补充各自的接单事件及时间戳。

## 配置与运行

配置位置为 services/trade/src/main/resources/application.yml，前缀为 o2o.delivery.escalation。所有实例使用相同阈值与共享库。交易节点编号的配置见 [P4](p4-validation.md)。

| 参数 | 默认值 | 说明 |
|---|---|---|
| enabled | true | 启动定时扫描。关闭后 HQ 仍可主动检查 |
| scan-ms | 15000 | 每轮结束后的间隔，每轮最多处理 200 张活跃配送单，按 ID 续扫 |
| warehouse-seconds | 180 | 外呼阈值 |
| voice-call-enabled | true | 关闭后跳过外呼 |
| rider-seconds | 180 | 自动加价阈值 |
| tip-amount | 2.00 | 每张配送单的自动加价金额 |
| switch-seconds | 360 | 切换阈值，须大于加价阈值 |
| alert-seconds | 1800 | 严格超过此时长才告警 |
| alert-user | HQ-0001 | 总部站内信接收人，部署时改为实际账号 |

扫描按动作分别提交事务。每次锁定配送单及订单，复核状态和治理日志。已执行的同类治理动作会被跳过。自动动作使用 M03 前缀、配送单号和动作生成固定键，数据库唯一索引提供额外保护。单个动作失败会回滚并记录警告，后续扫描在仍满足条件时重试。已切到备用运力后不会回到主运力追加小费。上线前核对历史未结单，开启调度会补做已到期动作。

## HQ 主动检查

~~~http
POST /api/v1/deliveries/{deliveryNo}/escalate
Authorization: Bearer <HQ_TOKEN>
Idempotency-Key: <UUID>
Content-Type: application/json

{"action":"AUTO_CHECK","reason":"SCHEDULED"}
~~~

响应 data 示例

~~~json
{"deliveryNo":"D202612220000902","action":"AUTO_CHECK","executed":true,"actions":["VOICE_CALL","ADD_TIP"]}
~~~

没有新动作时 executed 为 false，actions 为空数组。主动检查的所有动作同事务提交。同键重放返回首次结果，重新检查须使用新 UUID。旧有手动动作仍可按业务权限显式执行。外呼、通知等审计记录可能没有目标订单状态，第 53 号接口的 toStatus 和非订单操作的 orderNo 可为空，客户端应兼容。

Mock 先完成支付并创建配送单，再使用该单号主动检查。可通过 X-Mock-Elapsed-Seconds 模拟 179、180、360、1800、1801 秒。Mock 保存进程内动作记录，不运行后台任务。真实交易服务忽略该请求头。

## 验收与限制

按 [集成测试步骤](p4-validation.md) 复跑。tests/p3.py 检查边界、参数组合、幂等及两端契约。tests/p4.py 使用两个交易实例和 500 毫秒扫描间隔，调整临时数据库中的发单时间。验收覆盖以下场景。

- 同订单并发发单只生成一张配送单，后续调用复用原单。
- 临时移除仓库联系电话，确认加价可独立完成。恢复号码后只有一次成功外呼，电话脱敏。
- 无需手动请求即可切换备用运力。六次并发检查不重复执行，累计小费为 2.00 元，备用发单尝试仅一次。
- 超时仅有一条总部站内信。接单后并发检查只产生告警，签收后不再执行。
- 采用本地开发适配器，外呼结果为 MOCK_DIALED，运力切换记录在本地库。未向真实电话号码拨号，未向第三方平台发单或扣费。生产验收仍需渠道凭证、回执核对、外部请求幂等和故障恢复验证。
