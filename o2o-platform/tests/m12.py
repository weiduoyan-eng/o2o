"""Run the local delivery gate and save logs and results without using an existing database."""
import json
import os
from pathlib import Path
from shutil import which
import subprocess
import sys
import time

root=Path(__file__).resolve().parents[1]
output=root/"target"/"m12"
output.mkdir(parents=True,exist_ok=True)
maven=os.environ.get("O2O_MVN") or which("mvn")
npm=which("npm.cmd" if os.name=="nt" else "npm")
if not maven or not npm:
    raise SystemExit("Maven and npm are required")
python=[sys.executable,"-X","utf8"]
steps=[
    ("package",[maven,"-B","package"],root),
    ("web",[npm,"run","build"],root/"apps"/"web"),
    ("contract-mock",python+["tests/m10_contract.py","--mock"],root),
    ("dual-contract",python+["tests/p3.py"],root),
    ("mysql-redis-e2e",python+["tests/p4.py"],root),
    ("sandbox-channels",python+["tests/m11.py"],root),
    ("sandbox-settlement",python+["tests/m13.py"],root),
]
results=[]
for name,command,work in steps:
    begin=time.monotonic()
    log=output/(name+".log")
    print(f"Running {name}...",flush=True)
    with log.open("wb") as stream:
        completed=subprocess.run(command,cwd=work,stdout=stream,stderr=subprocess.STDOUT)
    results.append(dict(step=name,exitCode=completed.returncode,
                        seconds=round(time.monotonic()-begin,2),log=log.name))
    (output/"summary.json").write_text(json.dumps(results,indent=2)+"\n",encoding="utf8")
    if completed.returncode:
        print(log.read_bytes().decode("utf8",errors="replace")[-4000:])
        raise SystemExit(completed.returncode)
print(f"PASS M12 gate ({len(results)} steps). Evidence in {output}")
