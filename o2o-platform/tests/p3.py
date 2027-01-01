"""P3 integration checks. Uses local Spring Boot services, isolated H2 databases and test adapters."""
import io
import json
import zipfile
from decimal import Decimal
from concurrent.futures import ThreadPoolExecutor
import re
import subprocess
import time
import uuid
from contextlib import ExitStack
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request
from mock_acceptance import ops, expand, signature, http, OAS30Validator

work = Path("mock-server/target/p3")
work.mkdir(exist_ok=True)
bases = {}
outputs = {}
requests = []
mock_mode = False
# The test plan uses stable IDs, independent of YAML path ordering.
plan = """postV1AuthWxLogin
postV1AuthRefresh
getV1UsersMe
postV1ReferralBind
postV1ReferralPoster
getV1GeoReverse
getV1WarehousesRoute
getV1WarehousesNearby
getV1Fences
postV1Fences
putV1FencesId
deleteV1FencesId
getV1Banners
getV1Products
getV1ProductsId
getV1ProductsIdStock
postV1CartTopupSuggest
postV1GreetingCards
postV1OrdersPrecheck
postV1Orders
getV1Orders
getV1OrdersOrderNo
postV1OrdersOrderNoPay
postV1OrdersOrderNoCancel
postV1OrdersOrderNoRefund
postV1OrdersOrderNoConfirmReceipt
getV1OrdersOrderNoStatusLog
postV1CallbacksPayment
postV1CallbacksRefund
postV1Deliveries
getV1DeliveriesDeliveryNoTrack
postV1DeliveriesDeliveryNoTip
postV1DeliveriesDeliveryNoEscalate
postV1CallbacksDelivery
getV1SettlementsLedger
getV1SettlementsSummary
getV1SettlementsStatements
postV1SettlementsStatementsExport
postV2ProfitShareExecute
postV2ProfitShareRollback
postV2CallbacksProfitShare
getV1AdminWarehouses
postV1AdminWarehouses
putV1AdminWarehousesIdAudit
putV1AdminWarehousesIdStatus
getV1AdminProducts
postV1AdminProducts
putV1AdminProductsId
getV1AdminOrders
postV1AdminOrdersOrderNoIntervene
getV1AdminDashboardOverview
getV1AdminReportsFulfillment
getV1AdminAuditLogs
postV1VoiceCalls
getV1VoiceCallsId
postV1Notifications""".splitlines()
lookup = {op["operationId"]:(key,op) for key,op in ops.items()}
assert len(plan) == len(set(plan)) == 56 and set(plan) == set(lookup)
routes = [lookup[k] for k in plan]
errors = {}
tokens = {}
seed = "O20261222000090"


def launch(stack, shared=None):
    processes = {}
    names = ("identity", "geo", "catalog", "trade", "mock") if not shared else ("identity","geo","catalog","trade","trade2")
    for name in names:
        root = Path("mock-server" if name == "mock" else "services/"+name.rstrip("2"))
        jar, = (root/"target").glob("*.jar")
        with zipfile.ZipFile(jar) as bundle:
            common, = [entry for entry in bundle.namelist() if entry.startswith("BOOT-INF/lib/common-")]
            with zipfile.ZipFile(io.BytesIO(bundle.read(common))) as library:
                assert library.read("openapi.yaml")==Path("docs/openapi.yaml").read_bytes(), "Rebuild stale JAR: "+name
        log = work/(name+".log")
        out = stack.enter_context(log.open("wb"))
        args = ["java", "-Xmx192m", "-XX:ActiveProcessorCount=2", "-jar", str(jar),
                "--server.address=127.0.0.1", "--server.port=0", "--spring.profiles.active=default",
                "--o2o.callback.secret=mock-test-secret", "--o2o.jwt.secret="+secret]
        if shared:
            args.remove("--spring.profiles.active=default")
            if name.startswith("trade"):
                args.extend(["--o2o.delivery.escalation.scan-ms=500","--o2o.settlement.check.scan-ms=700"])
                args.append("--o2o.trade.node="+("2" if name=="trade2" else "1"))
            args += ["--spring.profiles.active=mysql", "--spring.sql.init.mode=never",
                     "--spring.datasource.url="+shared["url"], "--spring.datasource.username=p4",
                     "--spring.datasource.hikari.maximum-pool-size=12",
                     "--o2o.idempotency.redis.enabled=true", "--o2o.idempotency.redis.host=127.0.0.1",
                     "--o2o.idempotency.redis.port="+str(shared["redis"]),
                     "--o2o.wx.mock=true","--o2o.geo.mock=true","--o2o.mock.enabled=true",
                     "--o2o.poster.dir="+str((work/"posters").resolve())]
        elif name != "mock":
            args += ["--spring.datasource.url=jdbc:h2:mem:p3_"+name+";MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
                     "--spring.datasource.driver-class-name=org.h2.Driver","--spring.datasource.username=sa",
                     "--spring.datasource.password=", "--spring.sql.init.mode=always",
                     "--o2o.wx.mock=true","--o2o.geo.mock=true","--o2o.mock.enabled=true",
                     "--o2o.poster.dir="+str((work/"posters").resolve())]
        if name in ("geo","trade") and not shared:
            fixture = work/(name+"-fixture.sql")
            base = Path("tests/trade-fixture.sql").read_text(encoding="utf8") if name=="trade" else ""
            fixture.write_text(base+"\nUPDATE t_warehouse SET business_hours='00:00-00:00';\n",encoding="utf8")
            args.append("--spring.sql.init.data-locations="+fixture.resolve().as_uri())
        proc = subprocess.Popen(args, stdout=out, stderr=subprocess.STDOUT, env=shared["env"] if shared else None)
        stack.callback(proc.wait)
        stack.callback(proc.terminate)
        processes[name] = proc, log
    deadline = time.monotonic()+65
    for name,(proc, log) in processes.items():
        while True:
            text = log.read_text(errors="replace")
            match = re.search(r"Tomcat started on port (\d+)",text)
            if match:
                bases[name] = "http://127.0.0.1:"+match[1]
                break
            if proc.poll() is not None or time.monotonic() > deadline:
                raise RuntimeError(name+text[-1200:])
            time.sleep(.25)
    for role,user in (("HQ","HQ-0001"),("CONSUMER","U202612220001")):
        url = bases["identity"]+"/mock/token?"+urlencode(dict(role=role,userId=user))
        tokens[role] = json.load(http.open(url,timeout=5))["data"]["token"]


def service(path):
    group = path.split("/")[3]
    if group == "admin": group = path.split("/")[4]
    if group in ("users","auth","referral"): return "identity"
    if group in ("fences","warehouses","geo"): return "geo"
    if group in ("products","banners","cart","greeting-cards"): return "catalog"
    return "trade"


def request(index, body=None, ids=None, query=None, role=None, headers=None, target=None, offset=0):
    (method,path), op = routes[index-1]
    name = target or ("mock" if mock_mode else service(path))
    if body is None:
        body = op.get("requestBody",{}).get("content",{}).get("application/json",{}).get("example")
    if index in (20,21,22,23,24,25) and role is None:
        role = "LOGIN"
    if role is None:
        role = "HQ" if "HQ" in op.get("x-roles",[]) else "CONSUMER"
    h = {"Content-Type":"application/json"}
    if op.get("security") != [] and role:
        h["Authorization"] = "Bearer "+tokens[role]
    if "IdempotencyKey" in str(op.get("parameters")):
        h["Idempotency-Key"] = str(uuid.uuid4())
    if "/callbacks/" in path:
        ts = str(int(time.time())+offset)
        h.update({"X-Timestamp":ts,"X-Sign":signature(path,body,ts)})
    h.update(headers or {})
    url = bases[name]+path.format(**{"id":"1001","orderNo":seed+"4","deliveryNo":"D202612220000902",**(ids or {})})
    if query: url += "?"+urlencode(query)
    req = Request(url, None if body is None else json.dumps(body).encode(), {k:v for k,v in h.items() if v is not None}, method=method)
    try:
        response = http.open(req,timeout=12)
    except HTTPError as e:
        response = e
    with response:
        result = json.load(response)
        assert result.get("traceId") == response.headers.get("X-Trace-Id") and result.get("traceId"), (index,result)
        assert str(response.status) in op["responses"], (index,response.status)
        requests.append((name,index,response.status))
        return response.status,result


def call(i, **args):
    status, result = request(i, **args)
    op = routes[i-1][1]
    if status != 200: print("FAILED",i,status,result.get("message","")[:180],flush=True)
    data = result.get("data")
    outputs.setdefault(i,data)
    media = op.get("requestBody",{}).get("content",{}).get("application/json")
    if media:
        OAS30Validator(expand(media["schema"])).validate(args.get("body",media.get("example")))
    if status != 200 or result["code"]:
        errors[i] = [str(status)+" "+str(result["code"])+" "+result["message"][:150]]
    else:
        schema = expand(op["responses"]["200"])["content"]["application/json"]["schema"]
        issues = sorted(set(str(list(err.path))+" "+err.message[:80] for err in OAS30Validator(schema).iter_errors(result)))
        if issues: errors[i] = issues
    return data or {}


def expect(i,status,code,**args):
    actual, result = request(i,**args)
    assert (actual,result["code"]) == (status,code), (mock_mode,i,actual,result["code"],result["message"])
    schema = expand(routes[i-1][1]["responses"][str(status)])["content"]["application/json"]["schema"]
    OAS30Validator(schema).validate(result)
    return result.get("data")


def negative():
    for i,((method,path),op) in enumerate(routes,1):
        if op.get("security") != []:
            expect(i,401,40101,role="")
        if "HQ" in op.get("x-roles",[]):
            expect(i,403,40301,role="CONSUMER")
        if "IdempotencyKey" in str(op.get("parameters",[])):
            expect(i,400,40001,headers={"Idempotency-Key":None})
            expect(i,400,40001,headers={"Idempotency-Key":"invalid"})
        media = op.get("requestBody",{}).get("content",{}).get("application/json")
        if media:
            rule = expand(media["schema"])
            for field in rule.get("required",[])+[k for part in rule.get("allOf",[]) for k in part.get("required",[])]:
                expect(i,400,40001,body={k:v for k,v in media["example"].items() if k!=field})
        if "/callbacks/" in path:
            for header in ({"X-Sign":None},{"X-Sign":"bad"},{"X-Timestamp":None}):
                expect(i,400,40002,headers=header)
            expect(i,400,40002,offset=-310)
            expect(i,400,40002,offset=310)


def verify_delivery_area():
    items = [dict(skuId="SKU-1003-01",qty=1)]
    address = dict(receiver="test",phone="13800000000",detail="test")
    order = dict(items=items,warehouseId="1001",address=address)
    for invalid in (dict(lng=113.95),dict(lng=181,lat=22.54),dict(lng=113.95,lat=-91)):
        expect(20,400,40001,body=dict(order,address=dict(address,location=invalid)))
    outside = dict(lng=113.95,lat=22.555)  # Inside radius, outside fence.
    expect(19,404,40401,body=dict(items=items,**outside))
    expect(20,404,40401,body=dict(order,address=dict(address,location=outside)))
    far = dict(lng=114.04001,lat=22.56999)
    expect(20,404,40401,body=dict(order,address=dict(address,location=far)))
    for location, warehouse, fee, total in [
            (dict(lng=113.95,lat=22.54),"1001","5.00","24.90"),
            (far,"1002","8.00","27.90"),
            (None,"1001","5.00","24.90")]:
        if location:
            quote = expect(19,200,0,body=dict(items=items,**location))
            assert (quote["warehouseId"],quote["deliveryFee"],quote["payAmount"])==(warehouse,fee,total),quote
        shipping = dict(address,location=location) if location else address
        created = expect(20,200,0,body=dict(order,warehouseId=warehouse,address=shipping))
        assert (created["deliveryFee"],created["payAmount"])==(fee,total),created
        assert expect(24,200,0,ids=dict(orderNo=created["orderNo"]))["released"]


def storefront():
    north=dict(lng=113.95,lat=22.54)
    south=dict(lng=114.06,lat=22.55)
    for location,warehouse in ((north,"1001"),(south,"1002")):
        assert expect(7,200,0,query=location)["warehouseId"]==warehouse
    expect(7,400,40001,query=dict(north,skuIds=""))
    expect(7,404,40401,query=dict(south,skuIds="SKU-1002-01"))
    expect(7,404,40401,query=dict(lng=0,lat=0))
    for warehouse,count in (("1001",6),("1002",2)):
        query=dict(warehouseId=warehouse,pageSize=2)
        result=[expect(14,200,0,query=dict(query,page=i)) for i in range(1,5)]
        assert all(r["total"]==count for r in result),result
        assert len({r["spuId"] for page in result for r in page["list"]})==count
        assert not result[-1]["list"]
    assert expect(14,200,0,query=dict(warehouseId="1002",keyword="咖啡"))["total"]==0
    for term in ("蔬菜","spu-1003","b-01"):
        assert [r["spuId"] for r in expect(14,200,0,query=dict(warehouseId="1002",keyword=term))["list"]]==["SPU-1003"]
    assert expect(14,200,0,query=dict(keyword="%"))["total"]==0
    assert expect(14,200,0,query=dict(categoryId="CAT-FRESH",maxPrice="20.00"))["total"]==1
    assert len(expect(13,200,0,query=dict(position="HOME_MIDDLE")))==1
    items=[dict(skuId="SKU-1003-01",qty=1)]
    quote=expect(19,200,0,body=dict(items=items,**south))
    assert quote["warehouseId"]=="1002"
    order=expect(20,200,0,body=dict(items=items,warehouseId="1002",
        address=dict(receiver="test",phone="13800000000",detail="test",location=south)))
    assert order["payAmount"]==quote["payAmount"] and order["status"]=="PENDING_PAY"
    expect(24,200,0,ids=dict(orderNo=order["orderNo"]))


def referral_flow(shared):
    code="m09-"+uuid.uuid4().hex
    login=expect(1,200,0,body=dict(code=code))
    tokens["REF_TEST"]=login["token"]
    role="REF_TEST"
    blank=expect(3,200,0,role=role)
    assert blank["referrerId"] is None and blank["bindTime"] is None
    loc=dict(lng=113.95,lat=22.54)
    order=dict(warehouseId="1001",items=[dict(skuId="SKU-1001-01",qty=1)],
        address=dict(receiver="test",phone="13800000000",detail="test",location=loc))
    history=expect(20,200,0,body=order,role=role)["orderNo"]
    def scan(i):
        return expect(4,200,0,body=dict(referrerId=f" REF-{i} ",source="POSTER"),role=role)
    with ThreadPoolExecutor(6) as pool:
        bindings=list(pool.map(scan,range(6)))
    assert sum(r["firstBind"] for r in bindings)==1,bindings
    winner=bindings[0]["referrerId"]
    assert winner.startswith("REF-")
    assert all((r["referrerId"],r["bindTime"])==(winner,bindings[0]["bindTime"]) for r in bindings)
    for new_login in (dict(code=code),dict(code=code,referrerId="NEW-SCAN")):
        refreshed=expect(1,200,0,body=new_login)
        assert not refreshed["isNewUser"] and refreshed["userId"]==login["userId"]
        tokens[role]=refreshed["token"]
        profile=expect(3,200,0,role=role)
        assert (profile["referrerId"],profile["bindTime"])==(winner,bindings[0]["bindTime"])
    assert expect(22,200,0,role=role,ids=dict(orderNo=history))["referrerId"] is None
    expect(24,200,0,role=role,ids=dict(orderNo=history))
    fresh=expect(20,200,0,role=role,body=order)["orderNo"]
    snap=expect(22,200,0,role=role,ids=dict(orderNo=fresh))["referrerId"]
    assert snap==(winner if shared or mock_mode else None)
    expect(24,200,0,role=role,ids=dict(orderNo=fresh))
    if shared:
        return history,fresh,winner


def run(shared=False):
    loc = dict(lng=113.95,lat=22.54)
    addr = dict(receiver="test",phone="13800000000",detail="test",location=loc)
    cart = [dict(skuId="SKU-1001-01",qty=1)]
    order = dict(items=cart,warehouseId="1001",address=addr)
    login = call(1)
    tokens["LOGIN"] = login["token"]
    call(2,role="LOGIN",body={"refreshToken":login.get("token","test")})
    for i in (3,4,5): call(i,role="LOGIN")
    original = outputs[4]["referrerId"]
    assert expect(4,200,0,role="LOGIN",body={"referrerId":"NEW"})["referrerId"] == original
    assert expect(3,200,0,role="LOGIN")["referrerId"] == original
    global referral_evidence
    referral_evidence=referral_flow(shared)
    call(6,query=loc)
    call(7,query=dict(loc,skuIds="SKU-1001-01"))
    call(8,query=loc)
    call(9)
    fence = dict(warehouseId="1001",district="test",polygon=[[113.90,22.51],[113.94,22.51],[113.94,22.55],[113.90,22.51]])
    f = call(10,body=fence)
    fid = dict(id=f.get("id","2004"))
    call(11,body=fence,ids=fid)
    if shared:
        expect(12,409,40901,ids=fid)
        fid = dict(id=expect(10,200,0,body=dict(fence,warehouseId="1002"))["id"])
    call(12,ids=fid)
    call(13,query={"position":"HOME_TOP"})
    call(14)
    storefront()
    call(15,ids={"id":"SPU-1001"})
    call(16,ids={"id":"SPU-1001"},query={"warehouseId":"1001"})
    call(17)
    small = expect(17,200,0,body={"items":[dict(skuId="SKU-1003-01",qty=1)],"warehouseId":"1001"})
    assert not small["freeDelivery"] and small["gapAmount"]=="9.10" and small["suggestions"]
    call(18)
    unicode_card="祝"*19+"🎁"
    card_key={"Idempotency-Key":str(uuid.uuid4())}
    draft=expect(18,200,0,role="LOGIN",headers=card_key,body=dict(content=unicode_card))
    assert draft["length"]==20 and draft==expect(18,200,0,role="LOGIN",headers=card_key,body=dict(content=unicode_card))
    expect(18,400,40001,role="LOGIN",body=dict(content=unicode_card+"🎁"))
    expect(18,400,40001,role="LOGIN",body=dict(content="  "))
    gift=expect(15,200,0,ids=dict(id="SPU-1001"))
    assert [(r["name"],r["qty"]) for r in gift["bundleItems"]]==[("麒麟西瓜",1),("阳光玫瑰葡萄",1)]
    assert expect(15,200,0,ids=dict(id="SPU-1003"))["bundleItems"]==[]
    if shared or mock_mode:
        saved_order=dict(order,greetingCardId=draft["cardId"])
        expect(20,404,40401,role="CONSUMER",body=saved_order)
        gift_order=expect(20,200,0,body=saved_order)
        gift_ids=dict(orderNo=gift_order["orderNo"])
        assert expect(22,200,0,ids=gift_ids)["greetingCard"]==unicode_card
        expect(24,200,0,ids=gift_ids)
    poster=outputs[5]
    from urllib.parse import urlsplit,parse_qs
    assert parse_qs(urlsplit(poster["shareUrl"]).query)["referrerId"]==[poster["qrScene"].split("=",1)[1]]
    call(19,body=dict(items=cart,**loc))
    created = call(20,body=order)
    no = created.get("orderNo",seed+"1")
    ids = dict(orderNo=no)
    call(21)
    call(22,ids=ids)
    pay = call(23,ids=ids)
    cancel = call(20,body=order)
    call(24,ids=dict(orderNo=cancel.get("orderNo","unknown")))
    if mock_mode:
        demo = "O202612221000000001"
        expect(28,200,0)
        delivery = expect(30,200,0)
        for step in ("ACCEPTED","PICKED","DELIVERING"):
            expect(34,200,0,body=dict(deliveryNo=delivery["deliveryNo"],status=step))
        call(26,ids=dict(orderNo=demo))
    else:
        call(26)
        expect(39,409,40901,body=dict(orderNo=seed+"4"))
    call(27,ids=ids)
    event = dict(payNo=pay["payNo"],orderNo=no,result="SUCCESS",amount=created["payAmount"])
    expect(28,400,40001,body=dict(event,amount="0.01"))
    assert expect(22,200,0,ids=ids)["status"]=="PENDING_PAY"
    assert call(28,body=event)==expect(28,200,0,body=event)
    paid = expect(22,200,0,ids=ids)
    assert paid["status"]=="WAIT_ACCEPT" and paid["deliveryNo"] and paid["etaMinutes"]>0
    assert expect(31,200,0,ids=dict(deliveryNo=paid["deliveryNo"]),role="LOGIN")["currentLocation"] is None
    expect(31,404,40401,ids=dict(deliveryNo=paid["deliveryNo"]),role="CONSUMER")
    dispatch_no = seed+"6"
    if mock_mode:
        dispatch_no = expect(20,200,0,body=order)["orderNo"]
        pay_no = expect(23,200,0,ids={"orderNo":dispatch_no})["payNo"]
        expect(28,200,0,body=dict(event,payNo=pay_no,orderNo=dispatch_no))
    dispatch_body = dict(orderNo=dispatch_no,pickupAddress=addr,deliveryAddress=addr)
    if shared:
        with ThreadPoolExecutor(2) as pool:
            pair = list(pool.map(lambda target:expect(30,200,0,body=dispatch_body,role="HQ",target=target),("trade","trade2")))
        assert pair[0]["deliveryNo"]==pair[1]["deliveryNo"]
    created_delivery = call(30,body=dispatch_body,role="HQ")
    assert expect(30,200,0,body=dispatch_body,role="HQ")["deliveryNo"]==created_delivery["deliveryNo"]
    did = created_delivery["deliveryNo"] if mock_mode else "D202612220000902"
    call(31,ids={"deliveryNo":did},role="LOGIN" if mock_mode else "CONSUMER")
    call(32,body=dict(amount="1.00"))
    check = dict(action="AUTO_CHECK",reason="SCHEDULED")
    dispatch = dict(deliveryNo=did)
    expect(33,400,40001,ids=dispatch,body=dict(check,reason="RIDER_TIMEOUT"))
    assert expect(33,200,0,ids=dispatch,body=check,headers={"X-Mock-Elapsed-Seconds":"179"})["actions"]==[]
    if mock_mode:
        for seconds, actions in [(180,["VOICE_CALL","ADD_TIP"]),(359,[]),(360,["SWITCH_PROVIDER"]),
                                 (1800,[]),(1801,["ALERT"]),(2000,[])]:
            result = expect(33,200,0,ids=dispatch,body=check,headers={"X-Mock-Elapsed-Seconds":str(seconds)})
            assert result["actions"]==actions and result["executed"]==bool(actions)
    else:
        assert not expect(33,200,0,ids=dispatch,body=check,headers={"X-Mock-Elapsed-Seconds":"2000"})["executed"]
    call(33,ids=dispatch,body=dict(action="VOICE_CALL",reason="WAREHOUSE_TIMEOUT"),role="HQ")
    event = dict(deliveryNo=did,status="ACCEPTED",occurredAt="2026-12-22 10:45:00")
    expect(34,409,40901,body=dict(event,status="SIGNED"))
    assert call(34,body=event)==expect(34,200,0,body=event)
    order_id = {"orderNo":dispatch_no if mock_mode else seed+"2"}
    order_role = "LOGIN" if mock_mode else "CONSUMER"
    expect(26,409,40901,ids=order_id,role=order_role)
    for state, expected in [("PICKED","WAIT_PICKUP"),("DELIVERING","DELIVERING")]:
        update = dict(event,status=state)
        assert expect(34,200,0,body=update)==expect(34,200,0,body=update)
        assert expect(22,200,0,ids=order_id,role=order_role)["status"]==expected
    for at,lng in (("10:46:30",113.956),("10:46:15",113.954)):
        ping=dict(event,status="DELIVERING",occurredAt="2026-12-22 "+at,location=dict(lng=lng,lat=22.54))
        assert expect(34,200,0,body=ping)==expect(34,200,0,body=ping)
    expect(34,400,40001,body=dict(ping,location=dict(lng=181.0,lat=22.54)))
    lookup=dict(ids=dict(deliveryNo=did),role=order_role)
    route=expect(31,200,0,**lookup)
    assert [p["lng"] for p in route["track"]][-2:]==[113.954,113.956]
    assert route["currentLocation"]["lng"]==113.956 and route["remainSeconds"]>=0
    assert expect(26,200,0,ids=order_id,role=order_role)==expect(26,200,0,ids=order_id,role=order_role)
    final=expect(31,200,0,**lookup)
    assert final["status"]=="SIGNED" and final["remainMinutes"]==final["remainSeconds"]==0
    signed=dict(event,status="SIGNED",occurredAt="2026-12-22 10:50:00")
    expect(34,200,0,body=signed)
    assert expect(22,200,0,ids=order_id,role=order_role)["status"]=="COMPLETED"
    for i in (35,36,37,38): call(i)
    for party in ("WAREHOUSE","MARKET"):
        merchant=expect(39,200,0,body=dict(orderNo=seed+"3",
                merchantOnboarding=dict(partyType=party,applicationRef="P3-"+party)))
        assert merchant["status"]=="ACTIVE" and merchant["merchantId"]
    share = call(39,body=dict(orderNo=seed+"3"))
    event = dict(shareNo=share["shareNo"],orderNo=seed+"3",result="SUCCESS",receivers=share["receivers"])
    wrong = [dict(r) for r in share["receivers"]]
    wrong[0]["amount"],wrong[1]["amount"]=wrong[1]["amount"],wrong[0]["amount"]
    expect(41,400,40001,body=dict(event,receivers=wrong))
    assert call(41,body=event)==expect(41,200,0,body=event)
    assert expect(39,200,0,body=dict(orderNo=seed+"3",reconcile=True))["status"]=="BALANCED"
    pending = dict(orderNo=seed+"5",refundNo="R202612220000905")
    expect(40,409,40901,body=pending)
    confirmed = dict(pending,amount="29.90",result="SUCCESS")
    assert expect(29,200,0,body=confirmed)==expect(29,200,0,body=confirmed)
    first_rollback = call(40,body=pending)
    assert expect(40,200,0,body=pending)==first_rollback
    rows = expect(35,200,0)["list"]
    full = [r for r in rows if r["orderNo"]==pending["orderNo"]]
    assert len(full)==3 and all(r["netAmount"]=="0.00" and r["amount"]==r["rollbackedAmount"] for r in full)
    part = expect(25,200,0,role=order_role,ids=order_id,body=dict(reason="partial",amount="10.01"))
    notice = dict(orderNo=order_id["orderNo"],refundNo=part["refundNo"],amount="10.01",result="SUCCESS")
    expect(29,400,40001,body=dict(notice,amount="10.011"))
    assert expect(29,200,0,body=notice)==expect(29,200,0,body=notice)
    rows = expect(35,200,0)["list"]
    actual = {r["partyType"]:r["rollbackedAmount"] for r in rows if r["orderNo"]==order_id["orderNo"]}
    assert actual=={"WAREHOUSE":"2.00","MARKET":"0.50","HQ":"7.51"},actual
    totals = expect(36,200,0)
    assert totals["rollbackedAmount"]=="39.91",totals
    statements = expect(37,200,0)["list"]
    for line in statements:
        assert Decimal(line["grossAmount"])-Decimal(line["rollbackedAmount"])==Decimal(line["netAmount"])>=0
    assert sum(Decimal(r["netAmount"]) for r in rows)==sum(Decimal(r["netAmount"]) for r in statements)==Decimal(totals["netAmount"])
    refund = call(25,ids=ids,body=dict(reason="test"))
    event = dict(orderNo=no,refundNo=refund["refundNo"],amount="29.90",result="SUCCESS")
    expect(29,400,40001,body=dict(event,amount="0.01"))
    assert call(29,body=event)==expect(29,200,0,body=event)
    assert expect(22,200,0,ids=ids)["status"]=="REFUNDED"
    summary = outputs[36]
    assert sum(Decimal(summary[k]) for k in ("warehouse","market","hq"))==Decimal(summary["totalAmount"])
    expect(20,400,40001,body=dict(order,items=[dict(skuId="SKU-1001-01",qty=0)]))
    expect(20,400,40001,body=dict(order,greetingCard="a"*21))
    key = {"Idempotency-Key":str(uuid.uuid4())}
    with ThreadPoolExecutor(6) as pool:
        rows = list(pool.map(lambda _:expect(20,200,0,headers=key,body=order),range(6)))
    assert all(row == rows[0] for row in rows)
    expect(20,409,40903,headers=key,body=dict(order,greetingCard="changed"))
    assert expect(20,200,0,role="HQ",headers=key,body=order)["orderNo"] != rows[0]["orderNo"]
    expect(22,404,40401,role="CONSUMER",ids=dict(orderNo=rows[0]["orderNo"]))
    if not mock_mode:
        expect(20,400,40001,body=dict(order,items=[dict(skuId="SKU-1001-01",qty=2147483647),*cart]))
        limited = dict(order,items=[dict(skuId="SKU-1004-01",qty=12)])
        with ThreadPoolExecutor(2) as pool:
            attempts = list(pool.map(lambda _:request(20,body=limited),range(2)))
        assert sorted((status,r["code"]) for status,r in attempts)==[(200,0),(409,40902)]
        winner = next(r["data"]["orderNo"] for status,r in attempts if status==200)
        assert expect(24,200,0,ids=dict(orderNo=winner))["released"]
        assert expect(20,200,0,body=limited)["status"]=="PENDING_PAY"
    for price in ("19.89","218.01"):
        expect(47,400,40001,body={"title":"test","price":price,"shelfCode":"Z-90"})
    call(42)
    wh = call(43)
    wid = dict(id=wh.get("id","1004"))
    call(44,ids=wid)
    call(45,ids=wid)
    call(46)
    prod = call(47,body=dict(title="test",price="29.90",shelfCode="Z-99",categoryId="C1"))
    call(48,ids=dict(id=prod.get("spuId","SPU-1001")),body=dict(title="test2",price="30.00"))
    product_id=prod["spuId"]
    expect(48,200,0,ids=dict(id=product_id),body=dict(status="OFF_SALE"))
    expect(48,200,0,ids=dict(id=product_id),body=dict(status="ON_SALE"))
    sku="SKU-1003-01"
    query=dict(warehouseId="1001")
    before=expect(16,200,0,ids=dict(id=sku),query=query)
    stock=dict(warehouseId=1001,skuId=sku,delta=3,expectedVersion=before["version"])
    expect(48,200,0,ids=dict(id="SPU-1003"),body=dict(stock=stock))
    expect(48,409,40901,ids=dict(id="SPU-1003"),body=dict(stock=stock))
    after=expect(16,200,0,ids=dict(id=sku),query=query)
    assert (after["available"],after["locked"],after["version"])==(before["available"]+3,before["locked"],before["version"]+1)
    expect(48,409,40901,ids=dict(id="SPU-1003"),body=dict(stock=dict(stock,delta=-100000,expectedVersion=after["version"])))
    expect(48,200,0,ids=dict(id="SPU-1003"),body=dict(stock=dict(stock,delta=-3,expectedVersion=after["version"])))
    call(49)
    if not mock_mode:
        expect(50,409,40901,ids=dict(orderNo=seed+"1"))
    pending = expect(20,200,0,body=order)["orderNo"]
    call(50,ids=dict(orderNo=pending))
    for i in (51,52,53): call(i)
    voice = call(54,body=dict(phone="13800000000",orderNo=seed+"1",warehouseId="1001"))
    call(55,ids=dict(id=voice.get("id","test")))
    call(56,body=dict(userId="U202612220001",template="ORDER_DELIVERING"))
    verify_delivery_area()



def fields(data,prefix=""):
    if isinstance(data,list):
        return set().union(*(fields(row,prefix+"[]") for row in data))
    if not isinstance(data,dict):
        return set()
    result = set()
    for key,value in data.items():
        name = prefix+"."+key if prefix else key
        result.add(name)
        result.update(fields(value,name))
    return result


def compare(real,mock):
    lines = ["# P3 双端逐项对照", "", "两端均通过该操作的 OpenAPI 成功响应校验。差集按样例中实际出现的字段路径统计，数组按元素字段并集计算。空列表不提供元素证据。编号、时间及跨样本统计值不作相等断言。", "",
             "|序号|真实服务|方法与路径|真实请求数|Mock 请求数|契约校验|字段路径|","|---|---|---|---:|---:|---|---|"]
    for i,((method,path),op) in enumerate(routes,1):
        left,right=fields(real[i]),fields(mock[i])
        lines.append(f"|{i}|{service(path)}|`{method} {path}`|{counts[False][i]}|{counts[True][i]}|通过|一致|")
        assert left == right, (i, left-right, right-left)
    for i,keys in {4:["bound","referrerId"],7:["warehouseId"],17:["freeDelivery","gapAmount","currentAmount"],18:["saved","length"],
                   19:["pass","payAmount"],20:["amount","status","payAmount","splitRatio"],
                   22:["status","warehouseId"],24:["released","status"],25:["status"],
                   26:["status","settlementTriggered"],28:["orderStatus","deliveryCreated"],
                   29:["orderStatus"],30:["status"],31:["status"],32:["accepted","tipAmount"],
                   33:["executed","action"],34:["status"],39:["status"],40:["status"],
                   41:["shareStatus"],44:["auditResult"],45:["status"],50:["executed"]}.items():
        for key in keys:
            assert real[i][key]==mock[i][key], (i,key,real[i][key],mock[i][key])
    Path("docs/p3-matrix.md").write_text("\n".join(lines)+"\n",encoding="utf8")


if __name__=="__main__":
    if not __debug__:
        raise RuntimeError("Do not disable assertions")
    counts = {}
    secret = uuid.uuid4().hex+uuid.uuid4().hex
    with ExitStack() as stack:
        launch(stack)
        for mock_mode in (False,True):
            outputs,errors={},{}
            requests.clear()
            run()
            negative()
            for i,issues in sorted(errors.items()): print(i,"; ".join(issues)[:800])
            print("mock" if mock_mode else "services",len(outputs),"failed",len(errors),"requests",len(requests),
                  "negative",sum(r[2]>=400 for r in requests))
            assert len(outputs)==56 and not errors
            counts[mock_mode] = {i:sum(r[1]==i for r in requests) for i in outputs}
            if not mock_mode:
                real=outputs

        compare(real,outputs)
