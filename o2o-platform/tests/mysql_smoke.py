"""Windows MySQL 8 smoke test with an isolated data directory and no TCP listener."""
import subprocess
import tempfile
import time
import uuid
from pathlib import Path

with tempfile.TemporaryDirectory() as temp:
    memory = "O2O" + uuid.uuid4().hex
    common = ["mysqld", "--no-defaults", "--datadir=" + temp, "--console"]
    subprocess.run(common + ["--initialize-insecure"], check=True, timeout=90)
    flags = ["--shared-memory-base-name=" + memory]
    client = ["--no-defaults", "--protocol=MEMORY", *flags, "-uroot"]
    process = subprocess.Popen(common + ["--skip-networking", "--mysqlx=OFF", "--shared-memory", *flags])
    try:
        for _ in range(120):
            if process.poll() is not None:
                raise RuntimeError("MySQL startup failed")
            if not subprocess.run(["mysqladmin", *client, "ping"], capture_output=True).returncode:
                break
            time.sleep(.25)
        else:
            raise TimeoutError("MySQL startup")
        sql = Path("infra/sql/schema.sql").read_bytes()
        sql += b"\n" + Path("infra/sql/demo-data.sql").read_bytes()
        sql += b"\nSELECT COUNT(*) AS tables_created FROM information_schema.tables WHERE table_schema=DATABASE(); SELECT COUNT(*) AS warehouses FROM t_warehouse; SELECT COUNT(*) AS sku_count FROM t_sku;"
        subprocess.run(["mysql", *client, "--default-character-set=utf8mb4"], input=sql, check=True, timeout=60)
    finally:
        if process.poll() is None:
            subprocess.run(["mysqladmin", *client, "shutdown"], timeout=30)
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                process.terminate()
                process.wait()

