# M10 数据库与接口交付 · v1.10.0

## MySQL 建表和样例

从 o2o-platform 目录执行。

~~~sh
mysql --default-character-set=utf8mb4 -u root -p < infra/sql/schema.sql
mysql --default-character-set=utf8mb4 -u root -p < infra/sql/demo-data.sql
~~~

第一份脚本创建 34 张表，可重复执行。第二份只对全新的联调库执行一次，通过事务加载 3 个仓库、6 个商品、9 条库存、6 张历史订单及相应的支付、退款、配送和清分记录。生产部署使用结构脚本。已有环境执行 M10 增量脚本补充订单与清分角色唯一约束，执行前核对已有重复项。

[P4 自动化](../tests/p4.py) 用临时 MySQL 实例执行两次建表，验证样例加载前无仓库，验证两份 SQL 足以提供关联完整的联调数据，随后启动真实服务。关键关联与唯一索引的断言见 [数据库验收脚本](../tests/verify_database.py)。

## 导入与执行 56 个样例

在 o2o-platform 目录运行下列命令，依赖见 tests/requirements.txt。

~~~sh
mvn -q package
python -X utf8 tests/m10_contract.py --mock
python -X utf8 tests/p3.py
python -X utf8 tests/p4.py
~~~

将 [OpenAPI YAML](openapi.yaml) 作为导入源。合同校验入口也生成 target/m10/openapi.json，内容与 YAML 一致，并输出按 V1 53 项、V2 3 项分组的 target/m10/examples.json。校验继承参数、业务样例、响应模型和真实服务与 Mock 的 56 个路由。OpenAPI 解析器导入已执行。Apifox 或 YApi 客户端的实际导入未执行。

带业务状态的样例在 --mock 流程中按依赖执行。脚本自动启动回环 Mock、取测试身份、建立订单、取得支付和配送单号，并对写操作生成 UUID。不能用过期时间戳或静态示例单号替代已经执行的依赖步骤。开发工具手动联调可使用 [离线接口手册](同城闪送O2O_接口文档.html) 中的请求示例和签名输入说明。

## 回调与异常场景

| 场景 | 验收断言 |
|---|---|
| 支付、退款、配送、V2 分账回调 | 合法签名成功，相同有效事件重放结果一致。缺签、坏签、缺时间戳及超出正负 300 秒时间窗返回 40002 |
| 金额不符 | 支付金额不符不推进订单。退款和分账收款明细不符同样拒绝 |
| 订单与运费 | 缺地址、无效数量、超长贺卡和非法 UUID 拒绝，验证库存不足、业务失败、支付过期和模拟超时 |
| Mock 联调 | 状态和必要响应字段对齐真实业务，断言业务码与 traceId |
| 测试时间 | 隔离测试库将初始仓营业时段设为全天，并单独验证营业、停业和超时条件 |

M10 本地验收使用开发适配器和测试签名。第三方回调联调、现场前端录像和客户端导入回执属于待提供的现场证据。

[逐接口 MySQL 矩阵](p4-matrix.md) · [真实与 Mock 对照](p3-matrix.md) · [M10 增量 SQL](../infra/sql/upgrade-m10.sql)
