"""Generate the offline API reference directly from docs/openapi.yaml."""
from html import escape
import json
from pathlib import Path
import yaml

spec = yaml.safe_load(Path("docs/openapi.yaml").read_text(encoding="utf8"))
page = ["""<!doctype html><html lang="zh-CN"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>同城闪送 O2O · 接口手册</title>
<style>
body{max-width:1020px;margin:auto;padding:2em 5%;color:#19304a;font:16px/1.7 system-ui;background:#f6f8fb}
h1,h2{line-height:1.3}h2{margin-top:1.8em}summary{cursor:pointer;overflow-wrap:anywhere}
details{background:white;border:1px solid #dbe3ee;border-radius:8px;margin:8px 0;padding:14px}
b,a{color:#07665d}code,pre{font:14px/1.6 Consolas,monospace}pre{background:#10243b;color:#e3f4ef;padding:16px;overflow:auto}
input{width:100%;box-sizing:border-box;padding:14px;border:1px solid #b3c7da;border-radius:8px}
nav{position:sticky;top:0;background:#f6f8fb;padding:10px 0}small{color:#456381}
</style><main><small>同城闪送 O2O　/　开发与联调</small>""",
f'<h1>接口手册 · {spec["info"]["version"]}</h1>',
"""<p>本地 Mock 使用 <code>http://127.0.0.1:8080</code>。下载 <a href="openapi.yaml">OpenAPI 契约</a>。下方按业务域列出所有操作，展开可查字段、约束和请求响应样例。样例中的编号和日期仅用于说明。</p>
<details open><summary><b>1.2 迁移与调用顺序</b></summary>
<p>登录获取 token，受保护操作使用 Authorization 请求头，值为 Bearer 加空格和 token。角色以每个操作声明为准。后台使用本地 /mock/token?role=HQ 获取测试令牌。Mock 只在隔离环境使用。</p>
<p>写入类 POST 共 22 项，携带 Idempotency-Key，值为新 UUID。相同用户、路径、键和 JSON 在 24 小时内重放首次成功数据，异参返回 40903，失败后可重试。登录使用匿名作用域。预校验和凑单建议免键。四类回调按事件去重。通用重放缓存在进程内，重启即清空。业务服务另有数据库唯一约束。</p>
<p>创建订单需传 address 和至少一行商品，qty 为正整数，贺卡最多 20 字。使用返回的 orderNo 发起支付，再以返回的 payNo、orderNo、payAmount 签名回调。Mock 按内置商品单价和数量计算，满 29 元免配送费，未满按近距离 5 元模拟。配送按 ACCEPTED、PICKED、DELIVERING 顺序回调后确认收货。退款通知沿用退款申请所返 refundNo 和申请金额。</p>
<p>用 X-Mock-Scenario 在下单测试 insufficient-stock 或 biz-error（40902 或 40901），在逆地理解析测试 timeout（50003）。切换场景用新键。超时延迟可通过 o2o.mock.timeout-delay-ms 配置。统一响应 code 为 0 表示成功，traceId 与 X-Trace-Id 一致。</p></details>
<details><summary><b>四类回调签名规则</b></summary>
<p>X-Timestamp 为 Unix 秒，允许前后 300 秒。使用 o2o.callback.secret 配置的开发密钥，对下列字段以单个 LF 分隔后的 UTF-8 字节计算 HMAC-SHA256，X-Sign 为小写十六进制。缺少的可选值保留空行，末尾不额外加换行。验签失败返回 HTTP 400、40002。有效重复事件返回首次结果。</p>
<pre>支付  timestamp → payNo → orderNo → result → amount
退款  timestamp → REFUND → refundNo → orderNo → result → amount
配送  timestamp → DELIVERY → deliveryNo → status → occurredAt → lng → lat
分账  timestamp → PROFIT_SHARE → shareNo → orderNo → result → receiversDigest</pre>
<p>配送坐标取 location 内的 Java Double 字符串。分账按数组顺序把每项拼为 partyType|merchantId|amount，再用英文逗号连接。测试签名示例见 tests/mock_acceptance.py。真实厂商以各自协议为准。</p></details>
<nav><input type="search" placeholder="搜索路径、操作名或业务域" aria-label="搜索接口"></nav>"""]


def expand(x):
    if isinstance(x, list):
        return [expand(i) for i in x]
    if not isinstance(x, dict):
        return x
    if "$ref" in x:
        obj = spec
        for name in x["$ref"].split("/")[1:]:
            obj = obj[name]
        return expand(obj)
    return {k: expand(v) for k, v in x.items()}


def block(value):
    return "<pre>" + escape(json.dumps(value, ensure_ascii=False, indent=2)) + "</pre>"


for tag in spec["tags"]:
    page.append("<section><h2>" + escape(tag["name"]) + "</h2>")
    for path, group in spec["paths"].items():
        for method, op in group.items():
            if method == "parameters" or op["tags"][0] != tag["name"]:
                continue
            auth = " / ".join(op.get("x-roles", [])) or ("Bearer JWT" if op.get("security") != [] else "回调验签" if "/callbacks/" in path else "公开")
            page.append(f'<details class="api"><summary><b>{method.upper()}</b> <code>{escape(path)}</code>　{escape(op["summary"])}</summary>')
            page.append(f'<p>{op["operationId"]} · {auth}</p>' + escape(op.get("description","")))
            params = group.get("parameters", []) + op.get("parameters", [])
            if params:
                page.append("参数" + block(expand(params)))
            if "requestBody" in op:
                body = op["requestBody"]["content"]["application/json"]
                page.append("请求样例" + block(body["example"]) + "<details><summary>请求字段</summary>" + block(expand(body["schema"])) + "</details>")
            success = op["responses"]["200"]["content"]["application/json"]
            page.append("成功响应" + block(success["example"]) + "<details><summary>响应字段</summary>" + block(expand(success["schema"])) + "</details>")
            page.append("<ul>" + "".join(f'<li>{status} · {escape(expand(r)["description"])}</li>' for status,r in op["responses"].items() if status != "200") + "</ul></details>")
    page.append("</section>")
page.append("""</main><script>
document.querySelector('input').oninput=e=>{
 const q=e.target.value.trim().toLowerCase();
 for(const section of document.querySelectorAll('section')){
  for(const row of section.querySelectorAll('.api')){
   row.hidden=!(section.querySelector('h2').textContent+row.querySelector('summary').textContent+row.querySelector('p').textContent).toLowerCase().includes(q);
  }
  section.hidden=!section.querySelector('.api:not([hidden])');
 }
}
</script></html>""")
Path("docs/同城闪送O2O_接口文档.html").write_text("\n".join(page),encoding="utf8")
