"""Generate private demo settings once, outside the repository."""
from getpass import getpass
from pathlib import Path
import os
import bcrypt

directory = Path.home() / ".config" / "atlasrh"
directory.mkdir(parents=True, mode=0o700, exist_ok=True)
settings = directory / "demo.env"
lines = []
for role in ("RH", "MANAGER", "EMPLOYEE"):
    password = getpass(f"Demo {role} (12-72 bytes): ").encode()
    if not 12 <= len(password) <= 72:
        raise SystemExit("Invalid length")
    digest = bcrypt.hashpw(password, bcrypt.gensalt()).decode()
    lines.append(f"export DEMO_{role}_HASH='{digest}'\n")
with os.fdopen(os.open(settings, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w") as output:
    output.writelines(lines)
