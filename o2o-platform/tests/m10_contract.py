"""Validate the OpenAPI import artifact and run the 56-operation Mock example workflow."""
from argparse import ArgumentParser
import json
from pathlib import Path
import subprocess
import sys

from mock_acceptance import OAS30Validator, expand, ops, spec, validate


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--mock", action="store_true", help="Run all executable examples on an isolated Mock JVM")
    args = parser.parse_args()
    target = Path("target/m10")
    target.mkdir(parents=True, exist_ok=True)
    import_file = target / "openapi.json"
    import_file.write_text(json.dumps(spec, ensure_ascii=False, indent=2) + "\n", encoding="utf8")
    imported = json.loads(import_file.read_text(encoding="utf8"))
    assert imported == spec
    validate(imported)

    groups = {"v1": [], "v2": []}
    for (method, path), operation in ops.items():
        media = operation.get("requestBody", {}).get("content", {}).get("application/json")
        inherited = expand(spec["paths"][path].get("parameters", []))
        overrides = expand(operation.get("parameters", []))
        parameters = list({(p["in"], p["name"]): p for p in inherited + overrides}.values())
        path_names = {p["name"] for p in parameters if p["in"] == "path" and p.get("required")}
        expected_names = {part[1:-1] for part in path.split("/") if part.startswith("{")}
        assert path_names == expected_names, operation["operationId"]
        if media:
            OAS30Validator(expand(media["schema"])).validate(media["example"])
        response = expand(operation["responses"]["200"])["content"]["application/json"]
        OAS30Validator(response["schema"]).validate(response["example"])
        groups[path.split("/")[2]].append(dict(
            operationId=operation["operationId"], method=method, path=path,
            roles=operation.get("x-roles", []), parameters=parameters,
            request=media["example"] if media else None, response=response["example"],
        ))
    assert len(groups["v1"]) == 53 and len(groups["v2"]) == 3
    (target/"examples.json").write_text(json.dumps(groups, ensure_ascii=False, indent=2)+"\n",encoding="utf8")
    subprocess.run([sys.executable, "-X", "utf8", "tests/route_check.py"], check=True)
    print("PASS OpenAPI YAML/JSON import and all 56 request/response examples",flush=True)
    if args.mock:
        subprocess.run([sys.executable, "-X", "utf8", "tests/mock_acceptance.py"], check=True)


if __name__ == "__main__":
    main()
