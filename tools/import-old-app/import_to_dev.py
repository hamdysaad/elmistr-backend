"""Imports the old app's data into the dev server, and keeps what is there. Saves nothing without --apply.

It takes the copy without real people that disguise.py makes. The real data only goes, with --real, to a server that is closed to
everyone but the addresses of deploy/allow-me.sh, because everyone's sign-in code can be the same there.

Goes through SSH, as in deploy/connect-database.md, and never prints the password.
"""
import argparse
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path
from urllib.parse import quote

from run_local import LOCAL, settings

HERE = Path(__file__).resolve().parent
LOCAL_PORT = 3308
FACTS = """set -euo pipefail
curl -fsS -m 10 -o /dev/null http://127.0.0.1:8081/actuator/health || { echo "The backend is not healthy" >&2; exit 1; }
mysql -N elmistr_db -e "select max(cast(version as unsigned)), (select count(*) from users), (select count(*) from group_sessions) from flyway_schema_history where success"
grep '^DB_PASSWORD=' /etc/elmistr.env | cut -d= -f2-"""
# Asks nginx itself, from an address that is not on the list.
CLOSED = """set -euo pipefail
list=/etc/nginx/elmistr-allow.conf
grep -qx 'deny all;' "$list"
if grep -qE '^allow (all|127\\.)|/' "$list"; then echo "The list is too wide" >&2; exit 1; fi
host=$(sed -nE 's/^ *server_name +([a-z0-9][^;]*);.*/\\1/p' /etc/nginx/sites-available/elmistr-https | head -1)
for path in /actuator/health /api/auth/login /; do
  [ "$(curl -sk -m 10 -o /dev/null -w '%{http_code}' --resolve "$host:443:127.0.0.1" "https://$host$path")" = 403 ]
done
echo closed"""
BACKUP = """set -euo pipefail
umask 077
f=/root/elmistr-before-import-$(date +%Y%m%d-%H%M%S).sql.gz
mysqldump --single-transaction --quick --routines --triggers --default-character-set=utf8mb4 elmistr_db | gzip > "$f"
gzip -t "$f"
echo "$f" """
COUNTS = """mysql -N elmistr_db -e "select 'accounts', count(*) from users union all select 'children', count(*) from children union all select 'groups', count(*) from teaching_groups
union all select 'sessions', count(*) from group_sessions union all select 'results', count(*) from session_students" """


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    options.add_argument("--server", default="ubuntu@158.101.238.166")
    options.add_argument("--real", action="store_true", help="the data of the real people, for a closed server")
    options.add_argument("--take-logins", action="store_true", help="accounts there lose a phone or email that is also in the old app (default: stop)")
    options.add_argument("--apply", action="store_true", help="save the result")
    args = options.parse_args()
    source = "assistant" if args.real else "assistant_disguised"
    env = settings()
    address = re.match(r"jdbc:mysql://([^:/?]+)(?::(\d+))?", env.get("DB_URL") or "jdbc:mysql://localhost:3306/")
    if not address or address[1] not in LOCAL:
        sys.exit("DB_URL in .env is not on this computer.")
    # One connection carries the commands and the tunnel, because the network to the server is not always good.
    folder = tempfile.mkdtemp(prefix="dev", dir="/tmp")
    ssh = ["ssh", "-S", f"{folder}/s", "-o", "BatchMode=yes", "-o", "ConnectTimeout=20", "-o", "ServerAliveInterval=15", "-o", "ServerAliveCountMax=8"]

    def on_server(script):
        done = subprocess.run([*ssh, args.server, "sudo bash -s"], input=script, stdout=subprocess.PIPE, universal_newlines=True)
        if done.returncode:
            sys.exit("The dev server did not answer as expected. Nothing was changed.")
        return done.stdout.strip().splitlines()

    for tries_left in (4, 3, 2, 1, 0):
        if not subprocess.run([*ssh, "-M", "-f", "-N", "-o", "ExitOnForwardFailure=yes", "-L", f"127.0.0.1:{LOCAL_PORT}:127.0.0.1:3306", args.server], stdout=subprocess.DEVNULL).returncode:
            break
        if not tries_left:
            sys.exit("Could not connect to the dev server. Nothing was changed.")
        print("No connection. Trying again in 20 seconds ...", flush=True)
        time.sleep(20)
    try:
        facts, password = on_server(FACTS)
        version, people, sessions = facts.split("\t")
        print(f"Dev server: migration V{version}, {people} accounts, {sessions} sessions", flush=True)
        if int(version) < 44:
            sys.exit("The new release is not on the dev server yet. Try again when it is.")

        if args.real:
            on_server(CLOSED)
            print("The server is closed to everyone who is not on the list.", flush=True)

        def importer(*more):
            old = f"mysql://{quote(env.get('DB_USERNAME') or 'root', safe='')}:{quote(env.get('DB_PASSWORD', ''), safe='')}@127.0.0.1:{address[2] or 3306}/{source}"
            new = f"mysql://elmistr:{quote(password, safe='')}@127.0.0.1:{LOCAL_PORT}/elmistr_db"
            return subprocess.run([sys.executable, HERE / "import_old_app.py", "--report", "import-report-dev.csv", *more], cwd=HERE, env={**os.environ, "OLD_DB": old, "NEW_DB": new}).returncode

        if args.apply:
            print("Backup on the server:", on_server(BACKUP)[-1], flush=True)
        if importer(*["--apply"] * args.apply, *["--take-logins"] * args.take_logins):
            sys.exit(1)
        if args.apply:
            print("\nOn the dev server now:\n  " + "\n  ".join(on_server(COUNTS)))
    finally:
        subprocess.run([*ssh, "-O", "exit", args.server], stderr=subprocess.DEVNULL)
        shutil.rmtree(folder, ignore_errors=True)


if __name__ == "__main__":
    main()
