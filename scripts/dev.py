"""Start both local development processes. Ctrl-C shuts down both."""

import argparse
import os
from pathlib import Path
import shutil
import signal
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(
        description="Run the local NEXUS laptop client and API"
    )
    parser.add_argument(
        "--reload", action="store_true", help="enable development file watchers"
    )
    args = parser.parse_args()
    if sys.prefix == sys.base_prefix:
        raise SystemExit("Run this with the project virtual environment. See README.")
    npm = shutil.which("npm")
    if not npm or not (ROOT / "node_modules/next").exists():
        raise SystemExit("Install web dependencies with npm ci first.")
    api = [
        sys.executable,
        "-m",
        "uvicorn",
        "backend.nexus.main:app",
        "--host",
        "127.0.0.1",
        "--port",
        "4101",
    ]
    if args.reload:
        api.extend(["--reload", "--reload-dir", "backend"])
        web = [npm, "run", "web"]
    else:
        subprocess.run([npm, "run", "build"], cwd=ROOT, check=True)
        web = [
            npm,
            "run",
            "start",
            "-w",
            "@nexus/web",
            "--",
            "-H",
            "127.0.0.1",
            "-p",
            "4310",
        ]
    children = []

    def stop(_signal, _frame):
        raise KeyboardInterrupt

    signal.signal(signal.SIGTERM, stop)
    try:
        for command in (api, web):
            children.append(subprocess.Popen(command, cwd=ROOT, start_new_session=True))
        while all(child.poll() is None for child in children):
            time.sleep(0.3)
        return next(
            child.returncode or 0 for child in children if child.poll() is not None
        )
    except KeyboardInterrupt:
        return 0
    finally:
        for child in children:
            if child.poll() is None:
                os.killpg(child.pid, signal.SIGTERM)
        for child in children:
            try:
                child.wait(timeout=8)
            except subprocess.TimeoutExpired:
                os.killpg(child.pid, signal.SIGKILL)
                child.wait()


if __name__ == "__main__":
    sys.exit(main())
