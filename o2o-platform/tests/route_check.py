from pathlib import Path
import re
import yaml

spec = yaml.safe_load(Path("docs/openapi.yaml").read_text(encoding="utf8"))
expected = {(m, p) for p, ops in spec["paths"].items() for m in ops if m != "parameters"}
for source in ("mock-server/src", "services"):
    found = set()
    for file in Path(source).rglob("*Controller.java"):
        text = file.read_text(encoding="utf8")
        prefix = re.search(r'@RequestMapping\("([^"]*)"', text)
        for method, suffix in re.findall(r'@(Get|Post|Put|Delete|Patch)Mapping(?:\("([^"]*)"\))?', text):
            path = (prefix[1] if prefix else "") + suffix
            if path.startswith("/api/"):
                found.add((method.lower(), path))
    print(source, len(expected & found), "/", len(expected), "missing", sorted(expected - found))
    assert expected <= found
    if source.startswith("mock"):
        assert expected == found
