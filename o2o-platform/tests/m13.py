"""Exercise 24-hour payout, onboarding, signed results and return using an isolated HTTP bridge."""
from collections import Counter
from contextlib import ExitStack
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock, Thread
import json
import time
import uuid

import p3
from p4 import Sandbox


class Bridge(BaseHTTPRequestHandler):
    lock=Lock()
    counts=Counter()
    records={}
    applications=Counter()
    disagreement=False

    def log_message(self,*args):
        pass

    def do_POST(self):
        request=json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        action,data=request["action"],request["data"]
        key=self.headers["Idempotency-Key"]
        assert key
        with self.lock:
            self.counts[action]+=1
            if action=="onboard":
                self.applications[data["partyId"]]+=1
                result=dict(status="ACTIVE",merchantId="SANDBOX-"+data["partyId"])
                if data["partyId"]=="WH-1001" and self.applications[data["partyId"]]==1:
                    result=dict(status="PENDING")
            elif action=="share":
                assert data["payNo"]=="P202612220000903"
                self.records.setdefault(key,data)
                assert self.records[key]==data
                result=dict(accepted=True)
            elif action=="return":
                assert data["payNo"]=="P202612220000903"
                self.records.setdefault(key,data)
                assert self.records[key]==data
                result=dict(accepted=True,status="SUCCESS",receivers=data["receivers"])
            else:
                original=self.records["share:"+data["orderNo"]]
                refund=next((v for k,v in self.records.items() if k.startswith("return:") and
                             v["orderNo"]==data["orderNo"]),{})
                result=dict(shareNo=original["shareNo"],status="SUCCESS",shares=original["receivers"],
                            refundNo=refund.get("refundNo"),returns=refund.get("receivers",[]))
                if self.disagreement:
                    result["shares"]=[dict(original["receivers"][0],amount="0.01"),*original["receivers"][1:]]
        content=json.dumps(result).encode()
        self.send_response(200)
        self.send_header("Content-Type","application/json")
        self.send_header("Content-Length",str(len(content)))
        self.end_headers()
        self.wfile.write(content)


def main():
    p3.work=Path("target/m13")
    p3.work.mkdir(parents=True,exist_ok=True)
    with ExitStack() as stack:
        bridge=ThreadingHTTPServer(("127.0.0.1",0),Bridge)
        stack.callback(bridge.server_close)
        Thread(target=bridge.serve_forever,daemon=True).start()
        stack.callback(bridge.shutdown)
        db=Sandbox(stack)
        db.start_mysql()
        db.start_redis()
        no=p3.seed+"3"
        db.query(f"UPDATE t_profit_share SET trigger_at=NOW()+INTERVAL 1 HOUR WHERE order_no='{no}'")
        config=db.settings()
        config["env"].update(O2O_CHANNELS_MODE="sandbox",O2O_PROFIT_SHARE_SCAN_MS="400",
            O2O_CHANNELS_SETTLEMENT_URL=f"http://127.0.0.1:{bridge.server_port}/settlement")
        p3.secret=uuid.uuid4().hex*2
        p3.launch(stack,config)
        expect=p3.expect
        order=dict(orderNo=no)
        assert expect(39,200,0,body=dict(order,merchantOnboarding=dict(
            partyType="WAREHOUSE",applicationRef="M13-W")))["status"]=="PENDING"
        for party,ref in (("WAREHOUSE","M13-W"),("MARKET","M13-M")):
            result=expect(39,200,0,body=dict(order,merchantOnboarding=dict(partyType=party,applicationRef=ref)))
            assert result["status"]=="ACTIVE"
        expect(39,409,40901,body=order,headers={"X-Mock-Skip-Delay":"true"})
        assert Bridge.counts["share"]==0
        db.query(f"UPDATE t_profit_share SET trigger_at=NOW()-INTERVAL 1 SECOND WHERE order_no='{no}'")
        for _ in range(80):
            if db.query(f"SELECT status FROM t_profit_share_execution WHERE order_no='{no}'")=="SUBMITTED":
                break
            time.sleep(.15)
        else:
            raise AssertionError("The scheduler did not submit the due share")
        share=expect(39,200,0,body=order,target="trade2")
        assert share["status"]=="SUBMITTED" and Bridge.counts["share"]==1
        assert {r["merchantId"] for r in share["receivers"]}=={"SANDBOX-WH-1001","SANDBOX-MKT-001"}
        event=dict(order,shareNo=share["shareNo"],result="SUCCESS",receivers=share["receivers"])
        assert expect(41,200,0,body=event)==expect(41,200,0,body=event,target="trade2")
        expect(41,409,40901,body=dict(event,result="FAIL"))
        assert expect(39,200,0,body=dict(order,reconcile=True))["status"]=="BALANCED"
        Bridge.disagreement=True
        assert expect(39,200,0,body=dict(order,reconcile=True))["status"]=="MISMATCH"
        Bridge.disagreement=False
        db.query(f"UPDATE t_settlement_ledger SET amount=amount+0.01 WHERE order_no='{no}' AND party_type='HQ'")
        assert expect(39,200,0,body=dict(order,reconcile=True))["status"]=="MISMATCH"
        db.query(f"UPDATE t_settlement_ledger SET amount=amount-0.01 WHERE order_no='{no}' AND party_type='HQ'")
        refund=expect(25,200,0,ids=order,role="CONSUMER",body=dict(reason="M13 partial",amount="10.01"))
        event=dict(order,refundNo=refund["refundNo"],result="SUCCESS",amount="10.01")
        assert expect(29,200,0,body=event)==expect(29,200,0,body=event,target="trade2")
        returns=Bridge.records["return:"+refund["refundNo"]]["receivers"]
        assert {r["merchantId"]:r["amount"] for r in returns}=={"SANDBOX-WH-1001":"2.00","SANDBOX-MKT-001":"0.50"}
        assert Bridge.counts["return"]==1
        assert expect(39,200,0,body=dict(order,reconcile=True))["status"]=="BALANCED"
        assert db.query(f"SELECT SUM(amount-reversed_amount) FROM t_settlement_ledger WHERE order_no='{no}'")=="19.89"
        print(f"PASS M13 onboarding, due-time gating, multi-instance share, original return and channel reconciliation ({len(p3.requests)} HTTP requests)")


if __name__=="__main__":
    main()
