"""Build the verification matrix from the standalone Maven applications."""

import json
from pathlib import Path

samples = []
for pom in sorted(Path("samples").glob("*/pom.xml")):
    app = pom.parent
    required = ("README.md", "mvnw", "verify.sh")
    missing = [name for name in required if not (app / name).is_file()]
    if missing:
        raise SystemExit(f"{app} is missing {', '.join(missing)}")
    samples.append({"path": app.as_posix(), "node": (app / "package.json").is_file()})

print(f"has_samples={'true' if samples else 'false'}")
print(f"matrix={json.dumps({'include': samples}, separators=(',', ':'))}")
