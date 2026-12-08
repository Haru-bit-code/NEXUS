#!/usr/bin/env python3
"""Writes .env.production with fresh random secrets. Never overwrites an existing file."""

import os
import secrets
from pathlib import Path

path = Path(__file__).resolve().parents[1] / ".env.production"
text = f"""# Fill in the four blank values. Keep this file private.
NEXUS_DOMAIN=
NEXUS_ALLOWED_EMAILS=
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
NEXUS_DB_PASSWORD={secrets.token_hex(24)}
NEXUS_SESSION_KEY={secrets.token_hex(32)}
"""
try:
    handle = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
except FileExistsError:
    raise SystemExit(f"{path.name} already exists; leaving it unchanged.")
with os.fdopen(handle, "w") as out:
    out.write(text)
print(f"Wrote {path.name}")
