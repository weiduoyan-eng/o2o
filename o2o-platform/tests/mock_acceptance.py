"""Package mock-server first. The test starts its own loopback-only JVM."""
import hashlib
import hmac
import json
import re
import subprocess
import tempfile
import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, build_opener, ProxyHandler

import yaml
from openapi_spec_validator import validate
from openapi_schema_validator import OAS30Validator

spec = yaml.safe_load(Path("docs/openapi.yaml").read_text(encoding="utf8"))
validate(spec)
ops = {(m.upper(), p): op for p, group in spec["paths"].items()
       for m, op in group.items() if m != "parameters"}
assert len(ops) == len({o["operationId"] for o in ops.values()}) == 56
http = build_opener(ProxyHandler({}))
covered = set()
checks = []


def expand(node):
    if isinstance(node, list):
        return [expand(i) for i in node]
    if not isinstance(node, dict):
        return node
    if "$ref" in node:
        ref = spec
        for k in node["$ref"].split("/")[1:]:
            ref = ref[k]
        return expand(ref)
    return {k: expand(v) for k, v in node.items()}


def signature(path, b, ts):
    kind = path.split("/")[-1]
    loc = b.get("location", {})
    receivers = ",".join("|".join(row[k] for k in ("partyType", "merchantId", "amount"))
                         for row in b.get("receivers", []))
    parts = {
        "payment": ["payNo", "orderNo", "result", "amount"],
        "refund": ["REFUND", "refundNo", "orderNo", "result", "amount"],
        "delivery": ["DELIVERY", "deliveryNo", "status", "occurredAt", "lng", "lat"],
        "profit-share": ["PROFIT_SHARE", "shareNo", "orderNo", "result", "digest"]
    }[kind]
    fields = {**b, **loc, "digest": receivers}
    values = [str(fields.get(k, k if k.isupper() else "")) for k in parts]
    return hmac.new(b"mock-test-secret", "\n".join([ts, *values]).encode(), hashlib.sha256).hexdigest()


def token(role, user):
    return json.load(http.open(base + "/mock/token?" + urlencode(dict(role=role, userId=user)), timeout=5))["data"]["token"]


def call(method, path, *, payload=None, query=None, actor=None, status=200, code=0,
         headers=None, ids=None, omit=None, offset=0):
    op = ops[method, path]
    if not path.startswith("/api/"):
        raise ValueError(path)
    h = {"Content-Type": "application/json"}
    if actor is None:
        actor = admin if "HQ" in op.get("x-roles",[]) else consumer if op.get("security") != [] else ""
    if actor:
        h["Authorization"] = "Bearer " + actor
    media = op.get("requestBody", {}).get("content", {}).get("application/json", {})
    if payload is None:
        payload = media.get("example")
    if media and status == 200:
        OAS30Validator(expand(media["schema"])).validate(payload)
    if "IdempotencyKey" in str(op.get("parameters")):
        h["Idempotency-Key"] = str(uuid.uuid4())
    if "/callbacks/" in path:
        ts = str(int(time.time()) + offset)
        h.update({"X-Timestamp": ts, "X-Sign": signature(path, payload, ts)})
    h.update(headers or {})
    h.pop(omit, None)
    params = {"lng": 113.95, "lat": 22.54, "skuIds": "SKU-1001-01", "position": "HOME_TOP", "warehouseId": "1001"}
    if query is None:
        query = {q["name"]: params[q["name"]] for q in expand(op.get("parameters", []))
                 if q["in"] == "query" and q.get("required")}
    url = base + path.format(**{"id":"demo","orderNo":"O202612221000000001",
                               "deliveryNo":"D202612221000000001", **(ids or {})})
    req = Request(url + ("?" + urlencode(query) if query else ""),
                  None if payload is None else json.dumps(payload).encode(), h, method=method)
    try:
        response = http.open(req, timeout=8)
    except HTTPError as error:
        response = error
    with response:
        output = json.load(response)
        assert (response.status, output["code"]) == (status, code), (method, path, status, response.status, output["message"])
        assert response.headers["X-Trace-Id"] == output["traceId"] and output["traceId"]
        schema = expand(op["responses"][str(status)])["content"]["application/json"]["schema"]
        OAS30Validator(schema).validate(output)
    checks.append(status)
    if status == 200:
        covered.add((method, path))
    return output["data"]


def exercise():
    global consumer, admin
    consumer = admin = ""
    consumer = call("POST", "/api/v1/auth/wx-login")["token"]
    admin = token("HQ", "admin")
    orders = "/api/v1/orders"
    bind = "/api/v1/referral/bind"
    payment = "/api/v1/callbacks/payment"
    delivery = "/api/v1/callbacks/delivery"
    refund = "/api/v1/callbacks/refund"
    for (method, path), op in ops.items():
        sample = expand(op["responses"]["200"])["content"]["application/json"]
        OAS30Validator(sample["schema"]).validate(sample["example"])
        media = op.get("requestBody", {}).get("content", {}).get("application/json")
        if media:
            schema = expand(media["schema"])
            required = schema.get("required", []) + [k for part in schema.get("allOf",[]) for k in part.get("required",[])]
            for field in required:
                invalid = {k:v for k,v in media["example"].items() if k != field}
                call(method, path, payload=invalid, status=400, code=40001)
        if op.get("security") != []:
            call(method, path, actor="", status=401, code=40101)
        if "HQ" in op.get("x-roles",[]):
            call(method, path, actor=consumer, status=403, code=40301)
        if "IdempotencyKey" in str(op.get("parameters")):
            call(method, path, omit="Idempotency-Key", status=400, code=40001)
        if "/callbacks/" in path:
            for options in (dict(omit="X-Sign"), dict(omit="X-Timestamp"), dict(offset=-310), dict(offset=310),
                            dict(headers={"X-Sign":"invalid"})):
                call(method, path, status=400, code=40002, **options)
        if path.startswith(orders + "/{") or "/callbacks/" in path or path == "/api/v1/deliveries" or path.endswith(("/escalate","/rollback")):
            continue
        call(method, path)
    order = ops["POST", orders]["requestBody"]["content"]["application/json"]["example"]
    for invalid in ({k:v for k,v in order.items() if k!="address"}, dict(order, items=[]),
                    dict(order, items=[dict(qty=0, skuId="demo")]), dict(order, greetingCard="a"*21),
                    dict(order, address={}), dict(order, items=[dict(qty=1)])):
        call("POST", orders, payload=invalid, status=400, code=40001)
    call("POST", orders, headers={"Idempotency-Key":"invalid"}, status=400, code=40001)
    call("GET", orders, query={"pageSize":101}, status=400, code=40001)
    call("GET", "/api/v1/geo/reverse", query={}, status=400, code=40001)
    started = time.monotonic()
    call("GET", "/api/v1/geo/reverse", headers={"X-Mock-Scenario":"timeout"}, status=503, code=50003)
    assert time.monotonic() - started >= 0.1
    key = {"Idempotency-Key":str(uuid.uuid4())}
    for scenario, code in (("biz-error",40901),("insufficient-stock",40902)):
        call("POST", orders, headers={**key,"X-Mock-Scenario":scenario}, status=409, code=code)
    with ThreadPoolExecutor(6) as pool:
        results = list(pool.map(lambda _: call("POST", orders, headers=key), range(6)))
    assert all(x == results[0] for x in results)
    expiry = datetime.fromisoformat(results[0]["payExpireAt"])
    assert 580 < (expiry - datetime.now(timezone(timedelta(hours=8))).replace(tzinfo=None)).total_seconds() <= 600
    ids = {"orderNo":results[0]["orderNo"]}
    detail = orders + "/{orderNo}"
    assert call("GET", detail, ids=ids)["address"] == order["address"]
    call("GET", detail, ids={"orderNo":"missing"}, status=404, code=40401)
    call("POST", orders, headers=key, payload=dict(order,greetingCard="new"), status=409, code=40903)
    other = token("CONSUMER","other")
    assert call("POST", orders, headers=key, actor=other)["orderNo"] != ids["orderNo"]
    call("GET", detail, ids=ids, actor=other, status=404, code=40401)
    saved = call("POST", bind, headers=key)
    assert saved == call("POST", bind, headers=key)
    again = call("POST", bind, payload={"referrerId":"other"})
    assert again == dict(saved,firstBind=False)
    call("POST", detail+"/cancel", ids=ids)
    assert call("GET",detail,ids=ids)["status"] == "CANCELLED"
    call("POST",detail+"/pay",ids=ids,status=409,code=40901)
    call("POST",detail+"/pay",headers={"X-Mock-Scenario":"order-timeout"},status=410,code=41001)
    call("POST",detail+"/pay",headers={"X-Mock-Scenario":"timeout"},status=503,code=50003)
    pay = call("POST",detail+"/pay")
    assert pay["payNo"] == "P202612221000000001"
    event = ops["POST",payment]["requestBody"]["content"]["application/json"]["example"]
    call("POST",payment,payload=dict(event,amount="0.01"),status=400,code=40001)
    assert call("GET",detail)["status"] == "PENDING_PAY"
    assert call("POST",payment) == call("POST",payment)
    assert call("GET",detail)["status"] == "WAIT_ACCEPT"
    call("POST","/api/v1/deliveries")
    call("POST","/api/v1/deliveries/{deliveryNo}/escalate")
    call("POST",delivery,payload=dict(deliveryNo="D202612221000000001",status="SIGNED"),status=409,code=40901)
    for state in ("ACCEPTED","PICKED","DELIVERING"):
        body = dict(deliveryNo="D202612221000000001",status=state)
        assert call("POST",delivery,payload=body) == call("POST",delivery,payload=body)
    call("POST",detail+"/confirm-receipt")
    call("GET",detail+"/status-log")
    call("POST",detail+"/refund",payload={"reason":"demo","amount":"30.00"},status=400,code=40001)
    refund_info = call("POST",detail+"/refund")
    assert refund_info["refundNo"] == "R20261222001"
    call("POST",refund,payload=dict(orderNo="O202612221000000001",refundNo="R20261222001",
         result="SUCCESS",amount="0.01"),status=400,code=40001)
    assert call("POST",refund) == call("POST",refund)
    call("POST","/api/v2/profit-share/rollback",payload=dict(orderNo="O202612221000000001",refundNo=refund_info["refundNo"]))
    assert call("GET",detail)["status"] == "REFUNDED"
    profit = "/api/v2/callbacks/profit-share"
    assert call("POST",profit) == call("POST",profit)
    assert [r["toStatus"] for r in call("GET",detail+"/status-log")["list"]] == [
        "PENDING_PAY","WAIT_ACCEPT","PICKING","WAIT_PICKUP","DELIVERING","COMPLETED","REFUNDING","REFUNDED"]
    call("POST","/api/v1/greeting-cards",payload={"content":"a"*21},status=400,code=40001)
    assert call("POST","/api/v1/greeting-cards",payload={"content":"a"*20})["length"] == 20
    for price in ("19.89","218.01"):
        call("POST","/api/v1/admin/products",payload={"title":"gift","price":price,"shelfCode":"Z-99"},status=400,code=40001)
    for price in ("19.90","218.00"):
        call("POST","/api/v1/admin/products",payload={"title":"gift","price":price,"shelfCode":"Z-99"})
    assert covered == set(ops), set(ops)-covered
    print("PASS OpenAPI 3.0.3 | operations",len(covered),"| HTTP checks",len(checks),"| negative",sum(i>=400 for i in checks))

if __name__ == '__main__':
    jar, = Path("mock-server/target").glob("mock-server-*.jar")
    with tempfile.TemporaryDirectory() as folder:
        log = Path(folder) / "server.log"
        with log.open("wb") as out:
            server = subprocess.Popen(["java", "-jar", str(jar), "--server.address=127.0.0.1",
                                       "--server.port=0", "--o2o.mock.timeout-delay-ms=100", "--o2o.callback.secret=mock-test-secret"], stdout=out, stderr=subprocess.STDOUT)
            try:
                for _ in range(180):
                    match = re.search(r"Tomcat started on port (\d+)", log.read_text(errors="replace"))
                    if match:
                        base = "http://127.0.0.1:" + match[1]
                        exercise()
                        break
                    if server.poll() is not None:
                        raise RuntimeError(log.read_text(errors="replace")[-1500:])
                    time.sleep(.25)
                else:
                    raise TimeoutError("Mock startup")
            finally:
                server.terminate()
                server.wait()
