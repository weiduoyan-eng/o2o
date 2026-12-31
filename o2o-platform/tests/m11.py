"""Exercise the sandbox wire protocol over loopback with real MySQL/Redis-backed services."""
from collections import Counter
from contextlib import ExitStack
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from threading import Lock, Thread
from pathlib import Path
import json
import time
import uuid

import p3
from p4 import Sandbox, key


class Bridge(BaseHTTPRequestHandler):
    calls = Counter()
    effects = {}
    hold_dispatch = False
    lock = Lock()

    def log_message(self, *args):
        pass

    def do_POST(self):
        request = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        action, data = request["action"], request["data"]
        key = self.headers["Idempotency-Key"]
        assert key
        status = 200
        with self.lock:
            self.calls[(action,key)] += 1
            first = self.calls[(action,key)] == 1
            if action == "reverse":
                status, result = 503, {}
            elif action == "prepay":
                result = self.effects.setdefault(key, dict(appId="sandbox-app",timeStamp="1700000000",
                    nonceStr="nonce",package="prepay_id=sandbox",signType="RSA",paySign="sandbox-signature"))
            elif action == "dispatch":
                if self.hold_dispatch:
                    status, result = 504, {}
                elif data["provider"] == "PAOTUI-A":
                    result = dict(accepted=False)
                else:
                    result = self.effects.setdefault(key,dict(accepted=True))
            elif action == "dial":
                result = self.effects.setdefault(key,dict(callResult="SANDBOX_DIALED",durationSeconds=8))
            else:
                result = self.effects.setdefault(key,dict(accepted=True))
        if action in ("prepay","dial") and first:
            time.sleep(.8)  # The effect succeeded but the reply missed the caller's deadline.
        content = json.dumps(result).encode()
        self.send_response(status)
        self.send_header("Content-Type","application/json")
        self.send_header("Content-Length",str(len(content)))
        self.end_headers()
        try:
            self.wfile.write(content)
        except OSError:
            pass


def main():
    p3.work=Path("target/m11")
    p3.work.mkdir(parents=True,exist_ok=True)
    with ExitStack() as stack:
        bridge=ThreadingHTTPServer(("127.0.0.1",0),Bridge)
        stack.callback(bridge.server_close)
        thread=Thread(target=bridge.serve_forever,daemon=True)
        thread.start()
        stack.callback(bridge.shutdown)
        db=Sandbox(stack)
        db.start_mysql()
        db.start_redis()
        config=db.settings()
        config["env"].update(O2O_CHANNELS_MODE="sandbox",O2O_CHANNELS_TIMEOUT_MS="400",O2O_CHANNELS_MAP_FALLBACK="true")
        for channel in ("payment","delivery","map","voice"):
            config["env"][f"O2O_CHANNELS_{channel.upper()}_URL"]=f"http://127.0.0.1:{bridge.server_port}/{channel}"
        p3.secret=uuid.uuid4().hex*2
        p3.launch(stack,config)
        expect=p3.expect
        p3.tokens["LOGIN"]=expect(1,200,0,body=dict(code="m11-"+uuid.uuid4().hex))["token"]
        loc=dict(lng=113.95,lat=22.54)
        address=dict(receiver="test",phone="13800000000",detail="test",location=loc)
        order=dict(items=[dict(skuId="SKU-1001-01",qty=1)],warehouseId="1001",address=address)
        geo=expect(6,200,0,query=loc,role="LOGIN")
        assert geo["location"]==loc and "手动" in geo["address"]
        assert [n for (action,_),n in Bridge.calls.items() if action=="reverse"]==[2]

        def pay_order(hold):
            created=expect(20,200,0,body=order)
            no=created["orderNo"]
            ids=dict(orderNo=no)
            headers=key()
            payment=expect(23,200,0,ids=ids,headers=headers)
            assert payment["paymentParams"]["appId"]=="sandbox-app"
            assert payment==expect(23,200,0,ids=ids,headers=headers,target="trade2")
            assert Bridge.calls["prepay","payment:"+no]==2
            assert db.query(f"SELECT COUNT(*) FROM t_payment WHERE order_no='{no}'")=="1"
            event=dict(payNo=payment["payNo"],orderNo=no,result="SUCCESS",amount=created["payAmount"])
            Bridge.hold_dispatch=hold
            status=expect(28,200,0,body=event)
            assert status["deliveryCreated"] is not hold and status["orderStatus"]=="WAIT_ACCEPT",status
            assert status==expect(28,200,0,body=event,target="trade2")
            return no,event

        accepted,event=pay_order(False)
        no,provider=db.query(f"SELECT delivery_no,provider FROM t_delivery WHERE order_no='{accepted}'").split("\t")
        assert provider=="PAOTUI-B"
        assert Bridge.calls["dispatch",f"dispatch:{no}:PAOTUI-A"]==1
        assert Bridge.calls["dispatch",f"dispatch:{no}:PAOTUI-B"]==1

        pending,event=pay_order(True)
        assert db.query(f"SELECT COUNT(*) FROM t_delivery WHERE order_no='{pending}'")=="0"
        ambiguous=[(key,count) for (action,key),count in Bridge.calls.items() if action=="dispatch" and count==2]
        assert len(ambiguous)==1 and ambiguous[0][0].endswith(":PAOTUI-A")
        Bridge.hold_dispatch=False
        delivery=expect(30,200,0,body=dict(orderNo=pending,pickupAddress=address,deliveryAddress=address))
        assert delivery["provider"]=="PAOTUI-B"
        assert expect(28,200,0,body=event)["deliveryCreated"] is False

        voice_body=dict(phone="13800000000",orderNo=accepted,warehouseId="1001")
        headers=key()
        call=expect(54,200,0,body=voice_body,headers=headers)
        assert call["callResult"]=="SANDBOX_DIALED" and call["phone"]=="138****0000"
        assert call==expect(54,200,0,body=voice_body,headers=headers,target="trade2")
        assert [n for (action,_),n in Bridge.calls.items() if action=="dial"]==[2]
        assert db.query(f"SELECT COUNT(*) FROM t_voice_call WHERE order_no='{accepted}'")=="1"
        print(f"PASS M11 sandbox retry, map fallback, delivery recovery, and two-instance replay ({len(p3.requests)} HTTP requests)")


if __name__ == "__main__":
    main()
