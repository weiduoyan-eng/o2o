"""Run actual services against disposable loopback MySQL and Redis. No existing DB is used."""
from contextlib import ExitStack
from pathlib import Path
import os
import re
import secrets
import shutil
import socket
import subprocess
import tempfile
import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from threading import Barrier
import p3

HOST = "127.0.0.1"
p3.work = Path("target/p4")
p3.work.mkdir(parents=True, exist_ok=True)


def port():
    with socket.socket() as sock:
        sock.bind((HOST,0))
        return sock.getsockname()[1]


def stop(proc):
    if proc.poll() is None:
        proc.terminate()
        proc.wait(timeout=15)


def wait_ready(proc, check):
    for _ in range(150):
        if proc.poll() is not None:
            raise RuntimeError("Server failed to start. See target/p4 logs.")
        try:
            if check():
                return
        except OSError:
            pass
        time.sleep(.2)
    raise TimeoutError("Service startup")


class Sandbox:
    def __init__(self, stack):
        self.folder = Path(stack.enter_context(tempfile.TemporaryDirectory())).resolve()
        self.password = secrets.token_hex(24)
        self.dbport = port()
        self.rport = port()
        while self.rport == self.dbport:
            self.rport = port()
        self.stack = stack

    def mysql(self, sql, check=True):
        args = ["mysql","--no-defaults","--protocol=TCP","--host="+HOST,"--port="+str(self.dbport),
                "--connect-timeout=2","-uroot","--batch","--skip-column-names","--default-character-set=utf8mb4"]
        result = subprocess.run(args, input=sql.encode(),capture_output=True,timeout=45,
                                env=dict(os.environ,MYSQL_PWD=self.password))
        if result.returncode:
            if check:
                raise RuntimeError(result.stderr.decode(errors="replace")[:800])
            return None
        return result.stdout.decode().strip()

    def query(self, sql):
        return self.mysql("USE o2o_platform;\n"+sql)

    def start_mysql(self):
        log = self.stack.enter_context((p3.work/"mysql.log").open("wb"))
        datadir = self.folder/"data"
        base = ["mysqld","--no-defaults","--datadir="+str(datadir),"--console"]
        subprocess.run(base+["--initialize-insecure"],check=True,stdout=log,stderr=log,timeout=90)
        init = self.folder/"init.sql"
        init.write_text("ALTER USER 'root'@'localhost' IDENTIFIED BY '"+self.password+"';\n",encoding="ascii")
        proc = subprocess.Popen(base+["--mysqlx=OFF","--bind-address="+HOST,"--port="+str(self.dbport),
                               "--init-file="+str(init)],stdout=log,stderr=log)
        self.stack.callback(stop,proc)
        wait_ready(proc,lambda:self.mysql("SELECT 1",False)=="1")
        assert Path(self.mysql("SELECT @@datadir")).resolve()==datadir
        self.stack.callback(self.shutdown_mysql,proc)
        from verify_database import verify_database
        schema = Path("infra/sql/schema.sql").read_text(encoding="utf8")
        self.mysql(schema)
        assert self.query("SELECT COUNT(*) FROM t_warehouse")=="0"
        self.mysql(schema)
        self.mysql(Path("infra/sql/demo-data.sql").read_text(encoding="utf8"))
        verify_database(self.query)
        # Make business-hours assertions independent of the wall clock in this disposable database.
        self.query("UPDATE t_warehouse SET business_hours='00:00-00:00'")
        assert self.query("SELECT COUNT(*) FROM t_settlement_ledger")=="6"
        duplicate = self.mysql("""USE o2o_platform;
                INSERT INTO t_settlement_ledger(id,order_no,party_type,party_id,ratio,amount,period)
                SELECT 99999,order_no,party_type,party_id,ratio,amount,period
                FROM t_settlement_ledger LIMIT 1;""",check=False)
        assert duplicate is None, "Duplicate ledger unexpectedly accepted"
        # Smoke-test legacy column conversion separately, keeping the full schema test independent.
        self.mysql("""CREATE DATABASE p4_legacy;
                   USE p4_legacy;
                   CREATE TABLE t_user(id BIGINT PRIMARY KEY);
                   CREATE TABLE t_referral(id BIGINT PRIMARY KEY);
                   CREATE TABLE t_order(user_id BIGINT NOT NULL);
                   INSERT INTO t_user VALUES(8001);
                   INSERT INTO t_referral VALUES(9001);
                   INSERT INTO t_order VALUES(8001);""")
        upgrade = Path("infra/sql/upgrade-p4.sql").read_text(encoding="utf8")
        self.mysql(upgrade.replace("USE o2o_platform;", "USE p4_legacy;"))
        assert self.mysql("""USE p4_legacy;
                    INSERT INTO t_user VALUES(NULL);
                    INSERT INTO t_referral VALUES(NULL);
                    INSERT INTO t_order VALUES('U-test');
                    SELECT MAX(u.id),MAX(r.id),MIN(o.user_id),MAX(o.user_id) FROM t_user u
                    CROSS JOIN t_referral r CROSS JOIN t_order o;""")=="8002\t9002\t8001\tU-test"
        self.mysql("""USE p4_legacy;
                    CREATE TABLE t_settlement_ledger(order_no VARCHAR(32),party_type VARCHAR(16),amount DECIMAL(10,2),status VARCHAR(16));
                    CREATE TABLE t_profit_share_rollback(order_no VARCHAR(32),party_type VARCHAR(16),amount DECIMAL(10,2));
                    INSERT INTO t_settlement_ledger VALUES('legacy','HQ',75.00,'ROLLBACKED');
                    INSERT INTO t_profit_share_rollback VALUES('legacy','HQ',7.50);""")
        upgrade = Path("infra/sql/upgrade-m04.sql").read_text(encoding="utf8")
        self.mysql(upgrade.replace("USE o2o_platform;", "USE p4_legacy;"))
        assert self.mysql("SELECT CONCAT(status,':',reversed_amount) FROM p4_legacy.t_settlement_ledger")=="LEDGERED:7.50"
        self.mysql("CREATE USER 'p4'@'127.0.0.1' IDENTIFIED BY '"+self.password+"';"
                   "GRANT SELECT,INSERT,UPDATE,DELETE ON o2o_platform.* TO 'p4'@'127.0.0.1';")
        print("MySQL",self.mysql("SELECT VERSION()"),"orders",self.query("SELECT count(*) FROM t_order"),flush=True)

    def shutdown_mysql(self,proc):
        if proc.poll() is None:
            self.mysql("SHUTDOWN",False)
            try:
                proc.wait(timeout=20)
            except subprocess.TimeoutExpired:
                stop(proc)

    def redis(self,*args):
        with socket.create_connection((HOST,self.rport),timeout=2) as sock:
            with sock.makefile("rb") as stream:
                for parts in (("AUTH",self.password),args):
                    sock.sendall(("*%d\r\n"%len(parts)+"".join("$%d\r\n%s\r\n"%(len(x),x) for x in parts)).encode())
                    line=stream.readline().decode().strip()
                    if line.startswith("-"): raise RuntimeError(line)
                    if line.startswith("$"):
                        return stream.read(int(line[1:])).decode()
                return line[1:]

    def start_redis(self):
        binary = os.environ.get("REDIS_SERVER") or shutil.which("redis-server") or "../target/redis-tools/redis-server-5.0.14.1-windows-amd64.exe"
        config = self.folder/"redis.conf"
        config.write_text(f'bind {HOST}\nport {self.rport}\nrequirepass {self.password}\nsave ""\nappendonly no\n',encoding="ascii")
        log = self.stack.enter_context((p3.work/"redis.log").open("ab"))
        self.server = subprocess.Popen([str(Path(binary).resolve()),"redis.conf"],cwd=self.folder,stdout=log,stderr=log)
        self.stack.callback(stop,self.server)
        wait_ready(self.server,lambda:self.redis("PING")=="PONG")
        print(self.redis("INFO","server").splitlines()[1],flush=True)

    def settings(self):
        return {"url":f"jdbc:mysql://{HOST}:{self.dbport}/o2o_platform?serverTimezone=Asia/Shanghai&characterEncoding=utf8",
                "redis":self.rport,"env":dict(os.environ,SPRING_DATASOURCE_PASSWORD=self.password,
                    O2O_IDEMPOTENCY_REDIS_PASSWORD=self.password)}


def race(count, operation):
    gate = Barrier(count, timeout=10)
    def run(i):
        gate.wait()
        return operation("trade2" if i % 2 else "trade")
    with ThreadPoolExecutor(count) as pool:
        return list(pool.map(run, range(count)))


def key():
    return {"Idempotency-Key": str(uuid.uuid4())}


def stock(product="1003"):
    row = p3.expect(16,200,0,ids=dict(id="SPU-"+product),query=dict(warehouseId="1001"))
    return row["available"], row["locked"]


def verify_dispatch(db, order_no):
    no = db.query(f"SELECT delivery_no FROM t_delivery WHERE order_no='{order_no}'")
    where = f"delivery_no='{no}'"
    ids = dict(deliveryNo=no)
    check = dict(action="AUTO_CHECK",reason="SCHEDULED")
    def age(seconds):
        db.query(f"UPDATE t_delivery SET created_at=NOW()-INTERVAL {seconds} SECOND WHERE {where}")
    def audit():
        return db.query(f"SELECT action FROM t_delivery_escalation_log WHERE {where} ORDER BY action").splitlines()
    def wait_for(actions):
        for _ in range(60):
            if audit()==sorted(actions):
                return
            time.sleep(.15)
        raise AssertionError((no,actions,audit()))

    assert not p3.expect(33,200,0,ids=ids,body=check)["executed"]
    # Missing contact must roll back just the call; retry after restoring the warehouse phone.
    db.query("UPDATE t_warehouse SET phone=NULL WHERE id=1001")
    age(210)
    wait_for(["ADD_TIP"])
    assert db.query(f"SELECT count(*) FROM t_voice_call WHERE {where}")=="0"
    db.query("UPDATE t_warehouse SET phone='138****0001' WHERE id=1001")
    wait_for(["VOICE_CALL","ADD_TIP"])
    assert db.query(f"SELECT count(*) FROM t_voice_call WHERE {where} AND phone LIKE '%****%'")=="1"
    assert db.query(f"SELECT tip_amount FROM t_delivery WHERE {where}")=="2.00"
    assert db.query(f"SELECT count(*) FROM t_delivery_tip_log WHERE {where}")=="1"
    age(400)
    wait_for(["VOICE_CALL","ADD_TIP","SWITCH_PROVIDER"])
    results = race(6,lambda target:p3.expect(33,200,0,ids=ids,body=check,target=target))
    assert not any(r["executed"] for r in results)
    wait_for(["VOICE_CALL","ADD_TIP","SWITCH_PROVIDER"])
    assert db.query(f"SELECT CONCAT(provider,':',attempts) FROM t_delivery WHERE {where}")=="PAOTUI-B:2"
    assert db.query(f"SELECT COUNT(*) FROM t_delivery_attempt WHERE order_no='{order_no}' AND provider='PAOTUI-B'")=="1"
    age(1810)
    wait_for(["VOICE_CALL","ADD_TIP","SWITCH_PROVIDER","ALERT"])
    assert db.query(f"SELECT COUNT(*) FROM t_notification WHERE idempotency_key='M03:{no}:ALERT' "
                    "AND user_id='HQ-0001' AND channel='IN_APP' AND status='SENT'")=="1"
    assert p3.expect(33,200,0,ids=ids,body=check,target="trade2")["actions"]==[]
    assert len(audit())==4
    assert db.query(f"SELECT tip_amount FROM t_delivery WHERE {where}")=="2.00"
    # Signed/closed history cannot trigger any actions even when old.
    assert not p3.expect(33,200,0,ids=dict(deliveryNo="D202612220000903"),body=check)["executed"]
    accepted = p3.outputs[30]["deliveryNo"]
    assert db.query(f"SELECT count(*) FROM t_delivery WHERE order_no='{p3.seed}6'")=="1"
    p3.expect(34,200,0,body=dict(deliveryNo=accepted,status="ACCEPTED",occurredAt="2026-12-22 10:54:00"))
    db.query(f"UPDATE t_delivery SET created_at=NOW()-INTERVAL 1900 SECOND WHERE delivery_no='{accepted}'")
    race(4,lambda target:p3.expect(33,200,0,target=target,ids=dict(deliveryNo=accepted),body=check))
    assert db.query(f"SELECT action FROM t_delivery_escalation_log WHERE delivery_no='{accepted}'")=="ALERT"
    print("PASS M03 dual schedulers, call, tip, switch, alert and terminal guard",flush=True)


def verify_settlements(db, order):
    expect = p3.expect
    def wait_result(no, expected):
        for _ in range(80):
            if db.query(f"SELECT result FROM t_settlement_check WHERE order_no='{no}'")==expected:
                return
            time.sleep(.15)
        raise AssertionError(db.query("SELECT * FROM t_settlement_check"))

    def deliver():
        purchase = expect(20,200,0,body=dict(order,items=[dict(skuId="SKU-1003-01",qty=4)]))
        assert purchase["payAmount"]=="100.00"
        no = purchase["orderNo"]
        payment = expect(23,200,0,ids=dict(orderNo=no))
        expect(28,200,0,body=dict(payNo=payment["payNo"],orderNo=no,amount="100.00",result="SUCCESS"))
        did = db.query(f"SELECT delivery_no FROM t_delivery WHERE order_no='{no}'")
        for state in ("ACCEPTED","PICKED","DELIVERING"):
            expect(34,200,0,body=dict(deliveryNo=did,status=state,occurredAt="2026-12-22 10:45:00"))
        return no

    no = deliver()
    ids = dict(orderNo=no)
    where = f"order_no='{no}'"
    results = race(4,lambda target:expect(26,200,0,role="LOGIN",ids=ids,target=target))
    assert all(r["ledgerCount"]==3 for r in results)
    assert db.query(f"SELECT GROUP_CONCAT(amount ORDER BY party_type) FROM t_settlement_ledger WHERE {where}")=="75.00,5.00,20.00"
    wait_result(no,"BALANCED")
    db.query(f"UPDATE t_settlement_ledger SET amount=amount+0.01 WHERE {where} AND party_type='MARKET'")
    wait_result(no,"AMOUNT_MISMATCH")
    report = expect(36,200,0)["reconciliation"]
    assert dict(orderNo=no,result="AMOUNT_MISMATCH") in report["issues"],report
    db.query(f"UPDATE t_settlement_ledger SET amount=amount-0.01 WHERE {where} AND party_type='MARKET'")
    wait_result(no,"BALANCED")
    assert expect(36,200,0)["reconciliation"]["mismatchCount"]==0

    # A malformed snapshot cannot leave an order completed or half posted.
    no = deliver()
    where = f"order_no='{no}'"
    db.query(f"UPDATE t_order_snapshot SET split_ratio_json=JSON_OBJECT('warehouse',0.2,'market',0.1,'hq',0.8) WHERE {where}")
    expect(26,409,40901,role="LOGIN",ids=dict(orderNo=no))
    assert db.query(f"SELECT status FROM t_order WHERE {where}")=="DELIVERING"
    assert db.query(f"SELECT COUNT(*) FROM t_settlement_ledger WHERE {where}")=="0"
    db.query(f"UPDATE t_order_snapshot SET split_ratio_json=JSON_OBJECT('warehouse',0.3,'market',0.1,'hq',0.6) WHERE {where}")
    expect(26,200,0,role="LOGIN",ids=dict(orderNo=no))
    assert db.query(f"SELECT GROUP_CONCAT(amount ORDER BY party_type) FROM t_settlement_ledger WHERE {where}")=="60.00,10.00,30.00"
    request = expect(25,200,0,ids=dict(orderNo=no),body=dict(reason="partial",amount="0.01"))
    event = dict(orderNo=no,refundNo=request["refundNo"],amount="0.01",result="SUCCESS")
    expect(29,200,0,body=event)
    expect(29,200,0,body=event,target="trade2")
    assert db.query(f"SELECT SUM(amount-reversed_amount) FROM t_settlement_ledger WHERE {where}")=="99.99"
    assert db.query(f"SELECT COUNT(*) FROM t_profit_share_rollback WHERE {where}")=="1"
    wait_result(no,"BALANCED")
    verify_exports(db)
    print("PASS M04 settlement concurrency, snapshot, reversal and automated reconciliation",flush=True)


def verify_exports(db):
    import csv
    import io
    from decimal import Decimal
    from zipfile import ZipFile
    from xml.etree import ElementTree
    def export(period, fmt):
        task=p3.expect(38,200,0,body=dict(period=period,format=fmt))["taskId"]
        for _ in range(80):
            payload = db.query(f"SELECT HEX(content) FROM t_export_task WHERE task_id='{task}' AND status='SUCCESS'")
            if payload:
                return bytes.fromhex(payload)
            time.sleep(.15)
        raise AssertionError(task)
    period=db.query("SELECT period FROM t_settlement_ledger ORDER BY id DESC LIMIT 1")
    lines=list(csv.reader(io.StringIO(export(period,"CSV").decode("utf-8-sig"))))[1:]
    actual=p3.expect(37,200,0,query=dict(period=period))["list"]
    assert {r[0]:r[9] for r in lines}=={r["statementNo"]:r["netAmount"] for r in actual}
    assert all(Decimal(r[6])-Decimal(r[8])==Decimal(r[9]) for r in lines)
    # Synthetic historical groups exist only in the disposable acceptance database.
    groups=[f"({3000000+i},'TEST-{i}','WAREHOUSE','WH-TEST-{i}',0.20,1.00,'LEDGERED','2020-01')" for i in range(101)]
    db.query("INSERT INTO t_settlement_ledger(id,order_no,party_type,party_id,ratio,amount,status,period) VALUES "+",".join(groups))
    assert len(export("2020-01","CSV").decode("utf-8-sig").splitlines())==102
    with ZipFile(io.BytesIO(export("2020-01","EXCEL"))) as book:
        root=ElementTree.fromstring(book.read("xl/worksheets/sheet1.xml"))
        assert len(root.findall(".//{*}row"))==102
    print("PASS M04 exported net values and 101 groups in CSV/XLSX",flush=True)


def verify_fulfillment(db):
    expect=p3.expect
    items=[dict(skuId="SKU-1003-01",qty=1)]
    location=dict(lng=114.06,lat=22.55)
    order=dict(items=items,warehouseId="1002",
               address=dict(receiver="test",phone="13800000000",detail="test",location=location))
    price=db.query("SELECT price FROM t_sku WHERE sku_id='SKU-1003-01'")
    try:
        for amount,gap,fee in (("28.99","0.01","5.00"),("29.00","0.00","0.00")):
            db.query(f"UPDATE t_sku SET price={amount} WHERE sku_id='SKU-1003-01'")
            topup=expect(17,200,0,body=dict(items=items,warehouseId="1002"))
            assert topup["gapAmount"]==gap and topup["freeDelivery"]==(fee=="0.00")
            if gap!="0.00":
                recommended=[r["spuId"] for r in topup["suggestions"]]
                assert recommended[0]=="SPU-1001" and "SPU-1002" not in recommended
                for spu in recommended:
                    assert int(db.query("SELECT COUNT(*) FROM t_inventory i JOIN t_sku s ON s.sku_id=i.sku_id "
                                        f"WHERE i.warehouse_id=1002 AND i.available>0 AND s.spu_id='{spu}'"))>0
            else:
                assert not topup["suggestions"]
            precheck=expect(19,200,0,body=dict(items=items,**location))
            data=expect(20,200,0,body=order,target="trade2")
            assert precheck["deliveryFee"]==data["deliveryFee"]==fee
            expect(24,200,0,ids=dict(orderNo=data["orderNo"]))
        sku=p3.seed+"6"
        did=db.query(f"SELECT delivery_no FROM t_delivery WHERE order_no='{sku}'")
        db.query(f"UPDATE t_delivery SET eta_at=NOW()+INTERVAL 75 SECOND WHERE delivery_no='{did}'")
        options=dict(ids=dict(deliveryNo=did),role="CONSUMER")
        early=expect(31,200,0,**options)
        db.query(f"UPDATE t_delivery SET eta_at=NOW()-INTERVAL 1 SECOND WHERE delivery_no='{did}'")
        late=expect(31,200,0,**options,target="trade2")
        assert 60 < early["remainSeconds"]<=75 and late["remainSeconds"]==0
    finally:
        db.query(f"UPDATE t_sku SET price={price} WHERE sku_id='SKU-1003-01'")
    print("PASS M08 28.99/29.00 fee boundary and countdown",flush=True)


def verify_gift(db):
    import zipfile
    from urllib.parse import urlsplit,parse_qs
    poster = p3.expect(5,200,0,role="LOGIN",body=dict(scene="PRODUCT",productId="SPU-1001"))
    parsed=urlsplit(poster["posterUrl"])
    png = p3.http.open(p3.bases["identity"]+parsed.path,timeout=8).read()
    file = p3.work/"gift-qr.png"
    file.write_bytes(png)
    jar,=Path("services/identity/target").glob("*.jar")
    with zipfile.ZipFile(jar) as archive:
        core,=[name for name in archive.namelist() if name.startswith("BOOT-INF/lib/core-") and name.endswith(".jar")]
        decoder=p3.work/"qr-core.jar"
        decoder.write_bytes(archive.read(core))
    java=p3.work/"DecodeGiftQr.java"
    java.write_text("""
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import javax.imageio.ImageIO;
import java.io.File;
class DecodeGiftQr {
    public static void main(String[] args) throws Exception {
        var image = ImageIO.read(new File(args[0]));
        int w = image.getWidth(), h = image.getHeight();
        var source = new RGBLuminanceSource(w,h,image.getRGB(0,0,w,h,null,0,w));
        System.out.print(new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText());
    }
}
""",encoding="utf8")
    scanned=subprocess.check_output(["java","-cp",str(decoder),str(java),str(file)],timeout=20).decode()
    assert scanned==poster["shareUrl"]
    query=parse_qs(urlsplit(scanned).query)
    assert query["productId"]==["SPU-1001"]
    ref=query["referrerId"][0]
    code="gift-scan-"+uuid.uuid4().hex
    login=p3.expect(1,200,0,body=dict(code=code,referrerId=ref))
    p3.tokens["GIFT_SCAN"]=login["token"]
    p3.expect(4,200,0,role="GIFT_SCAN",body=dict(referrerId="OTHER"))
    assert p3.expect(3,200,0,role="GIFT_SCAN")["referrerId"]==ref
    count=db.query("SELECT COUNT(*) FROM t_order o JOIN t_order_snapshot s ON s.order_no=o.order_no "
                   "WHERE CHAR_LENGTH(o.greeting_card)=20 AND JSON_LENGTH(s.items_json,'$[0].bundleItems')=2")
    assert int(count)==1
    print("PASS M07 PNG QR, scan attribution and gift snapshot",flush=True)


def verify_admin(db):
    from urllib.parse import urlencode
    import json
    for owner in ("W-001","W-002"):
        url=p3.bases["identity"]+"/mock/token?"+urlencode(dict(role="WAREHOUSE",userId=owner))
        p3.tokens[owner]=json.load(p3.http.open(url,timeout=5))["data"]["token"]
    p3.expect(45,403,40301,role="W-002",ids=dict(id="1001"),body=dict(status="BUSY"))
    p3.expect(48,403,40301,role="W-001",ids=dict(id="SPU-1003"),body=dict(status="OFF_SALE"))
    p3.expect(50,403,40301,role="W-002",ids=dict(orderNo=p3.seed+"1"))
    p3.expect(45,200,0,role="W-001",ids=dict(id="1001"),body=dict(status="BUSY"))
    p3.expect(45,200,0,role="W-001",ids=dict(id="1001"),body=dict(status="ONLINE"))
    sku=dict(id="SKU-1003-01")
    query=dict(warehouseId="1001")
    old=p3.expect(16,200,0,ids=sku,query=query)
    adjust=dict(warehouseId=1001,skuId=sku["id"],delta=1,expectedVersion=old["version"])
    from concurrent.futures import ThreadPoolExecutor
    with ThreadPoolExecutor(2) as pool:
        outcomes=list(pool.map(lambda _: p3.request(48,ids=dict(id="SPU-1003"),body=dict(stock=adjust)),range(2)))
    assert sorted((status,r["code"]) for status,r in outcomes)==[(200,0),(409,40901)]
    new=p3.expect(16,200,0,ids=sku,query=query)
    assert new["available"]==old["available"]+1 and new["locked"]==old["locked"]
    p3.expect(48,200,0,ids=dict(id="SPU-1003"),body=dict(stock=dict(adjust,delta=-1,expectedVersion=new["version"])))
    logs=p3.expect(53,200,0,query=dict(pageSize=100))["list"]
    assert {"WAREHOUSE_AUDIT","WAREHOUSE_STATUS","PRODUCT_CREATE","PRODUCT_UPDATE","STOCK_ADJUST","FORCE_CANCEL"} <= {x["action"] for x in logs}
    assert all(x["traceId"] for x in logs if x["action"]=="STOCK_ADJUST")
    scoped=p3.expect(53,200,0,role="W-002",query=dict(pageSize=100))["list"]
    assert not any(x["action"] in ("STOCK_ADJUST","FORCE_CANCEL") for x in scoped)
    print("PASS M05 warehouse isolation, concurrent versioned inventory and shared audit",flush=True)


def verify_critical_lifecycle(db):
    expect=p3.expect
    loc=dict(lng=113.95,lat=22.54)
    checkout=dict(warehouseId="1001",items=[dict(skuId="SKU-1001-01",qty=1)],
                  address=dict(receiver="test",phone="13800000000",detail="test",location=loc))
    def new_order():
        order=expect(20,200,0,body=checkout)
        ids=dict(orderNo=order["orderNo"])
        payment=expect(23,200,0,ids=ids)
        return ids,dict(orderNo=ids["orderNo"],payNo=payment["payNo"],amount=order["payAmount"],result="SUCCESS")

    before=stock("1001")
    ids,event=new_order()
    no=ids["orderNo"]
    db.query(f"UPDATE t_order SET pay_expire_at=NOW()-INTERVAL 10 SECOND WHERE order_no='{no}'")
    expect(23,410,41001,ids=ids,target="trade2")
    assert stock("1001")==before
    assert db.query(f"SELECT status FROM t_payment WHERE order_no='{no}'")=="CLOSED"
    assert db.query(f"SELECT status FROM t_inventory_reservation WHERE order_no='{no}'")=="RELEASED"
    expect(28,409,40901,body=event)
    expect(24,410,41001,ids=ids)

    ids,event=new_order()
    no=ids["orderNo"]
    from threading import Barrier
    barrier=Barrier(2)
    def compete(kind):
        barrier.wait(timeout=5)
        return p3.request(28,body=event,target="trade") if kind==0 else p3.request(24,ids=ids,target="trade2")
    with ThreadPoolExecutor(2) as pool:
        paid,cancelled=list(pool.map(compete,(0,1)))
    assert sorted((status,result["code"]) for status,result in (paid,cancelled))==[(200,0),(409,40901)]
    if cancelled[0]==200:
        assert stock("1001")==before
        assert db.query(f"SELECT status FROM t_payment WHERE order_no='{no}'")=="CLOSED"
        assert db.query(f"SELECT COUNT(*) FROM t_delivery WHERE order_no='{no}'")=="0"
        ids,event=new_order()
        no=ids["orderNo"]
        expect(28,200,0,body=event)
    assert stock("1001")== (before[0]-1,before[1])
    expect(24,409,40901,ids=ids,target="trade2")
    detail=expect(22,200,0,ids=ids)
    did=dict(deliveryNo=detail["deliveryNo"])
    for state in ("ACCEPTED","PICKED","DELIVERING","SIGNED"):
        body=dict(did,status=state)
        expect(34,200,0,body=body)
        expect(34,200,0,body=body,target="trade2")
    assert expect(31,200,0,ids=did,role="LOGIN")["remainSeconds"]==0
    assert expect(26,200,0,ids=ids,role="LOGIN",target="trade2")["ledgerCount"]==3
    assert db.query(f"SELECT COUNT(*)=3 AND SUM(amount)=29.90 FROM t_settlement_ledger WHERE order_no='{no}'")=="1"
    refund=expect(25,200,0,ids=ids,body=dict(reason="M12 fulfillment",amount="10.01"))
    callback=dict(orderNo=no,refundNo=refund["refundNo"],amount="10.01",result="SUCCESS")
    assert expect(29,200,0,body=callback)==expect(29,200,0,body=callback,target="trade2")
    assert db.query(f"SELECT SUM(reversed_amount),SUM(amount-reversed_amount) FROM t_settlement_ledger WHERE order_no='{no}'")=="10.01\t19.89"
    assert db.query(f"SELECT STATUS FROM t_order WHERE order_no='{no}'")=="REFUNDED"
    print("PASS M12 expiration, payment/cancel race, delivery, settlement and refund E2E",flush=True)


def verify_shared(db):
    expect = p3.expect
    loc = dict(lng=113.95,lat=22.54)
    order = dict(warehouseId="1001",items=[dict(skuId="SKU-1003-01",qty=1)],
                 address=dict(receiver="test",phone="13800000000",detail="test",location=loc))
    def count():
        return int(db.query("SELECT COUNT(*) FROM t_order"))

    signed = p3.seed+"2"
    assert db.query(f"SELECT COUNT(*)=3 AND SUM(l.amount)=MAX(o.pay_amount) FROM t_settlement_ledger l "
                    f"JOIN t_order o ON l.order_no=o.order_no WHERE l.order_no='{signed}'")=="1"
    task = p3.outputs[38]["taskId"]
    for _ in range(50):
        if db.query(f"SELECT status FROM t_export_task WHERE task_id='{task}'")=="SUCCESS":
            break
        time.sleep(.1)
    else:
        raise AssertionError("Export did not complete after commit")
    before = count()
    available, locked = stock()
    # Keep coordinates inside the fence, then independently invalidate radius and opening hours.
    db.query("UPDATE t_warehouse SET radius=100 WHERE id=1001")
    offset = dict(lng=113.96,lat=22.54)
    expect(19,404,40401,body=dict(items=order["items"],**offset))
    expect(20,404,40401,target="trade2",body=dict(order,address=dict(order["address"],location=offset)))
    db.query("UPDATE t_warehouse SET radius=3000, business_hours="
             "CONCAT(DATE_FORMAT(DATE_ADD(UTC_TIMESTAMP(),INTERVAL 10 HOUR),'%H:00-'),"
             "DATE_FORMAT(DATE_ADD(UTC_TIMESTAMP(),INTERVAL 11 HOUR),'%H:00')) WHERE id=1001")
    expect(19,404,40401,body=dict(items=order["items"],**loc))
    expect(20,404,40401,target="trade2",body=order)
    assert count()==before and stock()==(available,locked)
    db.query("UPDATE t_warehouse SET business_hours='00:00-00:00' WHERE id=1001")
    headers = key()
    results = race(12,lambda target:expect(20,200,0,target=target,headers=headers,body=order))
    first = results[0]
    assert all(row==first for row in results) and count()==before+1
    assert stock()==(available-1,locked+1)
    no = first["orderNo"]
    assert db.query(f"SELECT o.referrer_id FROM t_order o JOIN t_user u ON u.id=o.user_id "
                    f"JOIN t_referral r ON r.user_id=u.id AND r.referrer_id=o.referrer_id "
                    f"WHERE o.order_no='{no}'")==expect(3,200,0,role="LOGIN")["referrerId"]
    expect(20,409,40903,target="trade2",headers=headers,body=dict(order,greetingCard="different"))
    assert first["amount"]=="19.90"
    print("PASS ledger, attribution, 12 simultaneous writes, conflict",flush=True)

    expect(48,200,0,ids=dict(id="SPU-1003"),body=dict(title="changed",price="25.00"))
    preview = expect(19,200,0,target="trade2",body=dict(items=order["items"],**loc))
    assert preview["amount"]=="25.00",preview
    assert expect(22,200,0,ids=dict(orderNo=no),target="trade2")["amount"]=="19.90"
    assert expect(24,200,0,ids=dict(orderNo=no),target="trade2")["released"]
    assert stock()==(available,locked)
    other = expect(20,200,0,target="trade2",role="CONSUMER",headers=headers,body=order)
    assert other["orderNo"]!=first["orderNo"] and other["amount"]=="25.00"
    expect(24,200,0,role="CONSUMER",ids=dict(orderNo=other["orderNo"]))
    assert stock()==(available,locked)
    retry = key()
    expect(45,200,0,ids=dict(id="1001"),body=dict(status="OFFLINE"))
    for target in ("trade","trade2"):
        expect(20,404,40401,target=target,body=order,headers=retry)
    expect(45,200,0,ids=dict(id="1001"),body=dict(status="ONLINE"))
    purchase = expect(20,200,0,body=order,headers=retry)
    assert purchase["amount"]==preview["amount"] and purchase["payAmount"]==preview["payAmount"]
    no = purchase["orderNo"]
    payment = expect(23,200,0,target="trade2",ids=dict(orderNo=no))
    event = dict(orderNo=no,payNo=payment["payNo"],amount=purchase["payAmount"],result="SUCCESS")
    assert expect(28,200,0,body=event)==expect(28,200,0,body=event,target="trade2")
    assert stock()==(available-1,locked)
    assert db.query(f"SELECT status FROM t_inventory_reservation WHERE order_no='{no}'")=="CONFIRMED"
    assert db.query(f"SELECT COUNT(*) FROM t_delivery WHERE order_no='{no}'")=="1"
    verify_dispatch(db,no)
    print("PASS price snapshot, cancellation, warehouse, payment and delivery",flush=True)

    initial = stock("1006")
    assert initial[0]>0
    limited = dict(order,items=[dict(skuId="SKU-1006-01",qty=initial[0])])
    attempts = race(2,lambda target:p3.request(20,target=target,body=limited))
    assert sorted((s,r["code"]) for s,r in attempts)==[(200,0),(409,40902)],attempts
    assert stock("1006")== (0,sum(initial))
    # Failure reserving the second SKU must roll back the first.
    expect(20,409,40902,body=dict(order,items=order["items"]+limited["items"]))
    assert stock()==(available-1,locked)
    winner = next(r["data"]["orderNo"] for s,r in attempts if s==200)
    expect(24,200,0,target="trade2",ids=dict(orderNo=winner))
    assert stock("1006")==initial
    batch = race(10,lambda target:expect(20,200,0,target=target,body=order))
    assert len({r["orderNo"] for r in batch})==10 and stock()==(available-11,locked+10)
    print("PASS competing inventory and distinct concurrent orders",flush=True)

    # Advance only a disposable fence receipt past its expiry, leaving the Redis marker alive.
    fence = dict(warehouseId="1002",district="expiry",polygon=[[113.90,22.51],[113.94,22.51],[113.94,22.55],[113.90,22.51]])
    fk = key()
    old = expect(10,200,0,body=fence,headers=fk)
    assert expect(10,200,0,body=dict(reversed(list(fence.items()))),headers=fk)==old
    where = f"JSON_UNQUOTE(JSON_EXTRACT(payload,'$.id'))='{old['id']}'"
    assert db.query(f"UPDATE t_api_receipt SET expires_at=NOW()-INTERVAL 1 SECOND WHERE {where}; SELECT ROW_COUNT()")=="1"
    assert expect(10,200,0,body=fence,headers=fk)["id"]!=old["id"]
    receipts = int(db.query("SELECT COUNT(*) FROM t_api_receipt"))
    assert receipts==int(db.redis("DBSIZE"))>0
    assert 86000<int(db.redis("TTL",db.redis("RANDOMKEY")))<=86400
    assert db.query("SELECT COUNT(*) FROM t_api_receipt WHERE payload IS NULL OR "
                    "TIMESTAMPDIFF(SECOND,NOW(),expires_at) NOT BETWEEN 86000 AND 86400")=="0"
    before = count()
    stop(db.server)
    expect(20,503,50002,target="trade2",body=order)
    assert count()==before
    db.start_redis()
    assert db.redis("DBSIZE")=="0"
    assert expect(20,200,0,body=order,headers=retry,target="trade2")==purchase
    expect(20,409,40903,body=dict(order,greetingCard="changed"),headers=retry,target="trade")
    assert count()==before and stock()==(available-11,locked+10)
    print("PASS Redis outage and cold restart replay",receipts,"receipts",flush=True)
    verify_settlements(db,order)
    verify_admin(db)
    verify_gift(db)
    verify_fulfillment(db)
    verify_critical_lifecycle(db)
    assert db.query(f"SELECT COUNT(*) FROM t_profit_share WHERE order_no='{p3.seed}2' "
                    "AND TIMESTAMPDIFF(SECOND,created_at,trigger_at)=86400")=="3"
    old,new,winner=p3.referral_evidence
    assert db.query(f"SELECT referrer_id IS NULL FROM t_order WHERE order_no='{old}'")=="1"
    assert db.query(f"SELECT o.referrer_id FROM t_order o JOIN t_referral r ON CAST(r.user_id AS CHAR)=o.user_id "
                    f"WHERE o.order_no='{new}' AND o.referrer_id=r.referrer_id")==winner
    print("PASS M09 concurrent binding, login continuity and immutable order snapshot",flush=True)


def matrix():
    lines = ["# P4 MySQL + Redis", "",
             f"{len(p3.requests)} HTTP requests across 5 JVMs. Expected negative responses are included.", "",
             "| # | Service | Operation | 200 | 4xx | 503 | Result |",
             "|---|---|---|---:|---:|---:|---|"]
    for i, ((method,path),_) in enumerate(p3.routes,1):
        status = [code for _,index,code in p3.requests if index==i]
        names = sorted({name for name,index,_ in p3.requests if index==i})
        assert 200 in status and all(code in (200,503) or 400<=code<500 for code in status)
        lines.append(f"|{i}|{', '.join(names)}|`{method} {path}`|{status.count(200)}|"
                     f"{sum(400<=code<500 for code in status)}|{status.count(503)}|PASS|")
    Path("docs/p4-matrix.md").write_text("\n".join(lines)+"\n",encoding="utf8")


def main():
    if not __debug__: raise RuntimeError("Do not disable assertions")
    with ExitStack() as stack:
        db=Sandbox(stack)
        db.start_mysql()
        db.start_redis()
        p3.secret=secrets.token_hex(40)
        p3.launch(stack,db.settings())
        p3.run(shared=True)
        p3.negative()
        print("Shared MySQL",len(p3.outputs),"operations",len(p3.requests),"requests",flush=True)
        assert len(p3.outputs)==56 and not p3.errors,p3.errors
        verify_shared(db)
        matrix()
        print("PASS",len(p3.requests),"HTTP requests")


if __name__=="__main__":
    main()
