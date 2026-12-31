#!/bin/bash
# Moves the old app's data into a new database, all on this computer. Asks before it saves. See README.md.
# "run-local.sh copy" first copies the old app's database to this computer.
set -euo pipefail
cd "$(dirname "$0")"
[ -d .venv ] || python3 -m venv .venv
.venv/bin/pip install -q -r requirements.txt
[ "${1:-}" = copy ] && { shift; exec .venv/bin/python copy_old_database.py "$@"; }
exec .venv/bin/python run_local.py "$@"
