"""Does all the steps of README.md on this computer: makes the new database, its tables, a try, and saves after a yes.

Reads the name and password for MySQL from the .env of the backend, and never prints them. Refuses any other computer.
"""
import argparse
import os
import re
import signal
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path
from urllib.parse import quote

import pymysql

HERE = Path(__file__).resolve().parent
BACKEND = HERE.parent.parent
LOCAL = {"localhost", "127.0.0.1"}
IDLE = 1800  # Seconds. A backend closes or uses its connections sooner, so one that slept longer is a window of DataGrip or alike.


def settings():
    found = {}
    file = BACKEND / ".env"
    for line in file.read_text(encoding="utf-8").splitlines() if file.exists() else []:
        key, sign, value = line.partition("=")
        if sign and not key.lstrip().startswith("#"):
            found[key.strip()] = value.strip()
    return found


def tables(connection, database):
    with connection.cursor() as sql:
        sql.execute("select table_name from information_schema.tables where table_schema = %s", (database,))
        return {row[0].lower() for row in sql.fetchall()}


def make_tables(url, port, command):
    """Starts the backend on a port of its own until it is ready, so that it runs its migrations. Then stops it."""
    log = tempfile.NamedTemporaryFile("w+", prefix="elmistr-", suffix=".log", delete=False)
    environment = {**os.environ, "DB_URL": url, "SERVER_PORT": str(port), "TEST_DATA_PASSWORD": ""}
    process = subprocess.Popen(command, cwd=BACKEND, env=environment, stdout=log, stderr=log, shell=True, start_new_session=True)
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    try:
        for _ in range(600):
            if process.poll() is not None:
                sys.exit(f"The backend did not start. The reason is at the end of {log.name}")
            try:
                if b'"UP"' in opener.open(f"http://127.0.0.1:{port}/actuator/health", timeout=2).read():
                    return
            except OSError:
                pass
            time.sleep(1)
        sys.exit(f"The backend was not ready after 10 minutes. See {log.name}")
    finally:
        if process.poll() is None:
            os.killpg(process.pid, signal.SIGTERM)
            process.wait(60)


def switch(connection, main_name, new, sure):
    """The new database gets the name of the one that the backend uses, which is kept under another name. All or nothing."""
    with connection.cursor() as sql:
        sql.execute("select count(*) from information_schema.tables where table_schema = %s and table_name = 'users'", (new,))
        if not sql.fetchone()[0]:
            sys.exit(f"There is no {new} with imported data. Run the import first.")
        sql.execute(f"select count(*) from `{new}`.users")
        people = sql.fetchone()[0]
        if people < 2:
            sys.exit(f"{new} has no imported data yet. Run the import first.")
        sql.execute("""select p.id, p.db, p.command, p.time, group_concat(concat(a.attr_name, '=', a.attr_value) separator ', ')
                       from information_schema.processlist p left join performance_schema.session_connect_attrs a
                         on a.processlist_id = p.id and a.attr_name in ('program_name', '_client_name', '_pid', '_runtime_version')
                       where p.db in (%s, %s) and (p.command <> 'Sleep' or p.time < %s or p.id in (select trx_mysql_thread_id from information_schema.innodb_trx))
                       group by p.id, p.db, p.command, p.time""", (main_name, new, IDLE))
        users = sql.fetchall()
        sql.execute("set session lock_wait_timeout = 10")
        if users:
            print("\n".join(f"  {db}: {command} for {seconds} s, {program or 'a program without a name'}" for _, db, command, seconds, program in users))
            sys.exit(f"These still use {main_name} or {new}. Stop the backend, and disconnect DataGrip or IntelliJ from them. Then try again.")
        kept = f"{main_name}_before_{time.strftime('%Y%m%d_%H%M%S')}"
        print(f"\n{new} ({people} accounts) becomes {main_name}. What is in {main_name} now is kept as {kept}.")
        if not sure and input("Do it? Type yes: ").strip().lower() != "yes":
            sys.exit(f"Nothing was renamed. Later: ./run-local.sh --switch")
        for name in (main_name, kept):
            sql.execute(f"create database if not exists `{name}` character set utf8mb4")
        # MySQL cannot rename a database, but it moves all tables in one step.
        moves = [f"`{main_name}`.`{t}` to `{kept}`.`{t}`" for t in sorted(tables(connection, main_name))]
        moves += [f"`{new}`.`{t}` to `{main_name}`.`{t}`" for t in sorted(tables(connection, new))]
        sql.execute("rename table " + ", ".join(moves))
        if not tables(connection, new):
            sql.execute(f"drop database `{new}`")
    print(f"\nDone. The backend now uses the imported data, with no change to .env. Your data from before is in {kept}.")


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    options.add_argument("--old", default="assistant", help="the database of the old app (default assistant)")
    options.add_argument("--new", default="elmistr_import", help="the database to make (default elmistr_import)")
    options.add_argument("--switch", action="store_true", help="only give an imported database the name of the one that the backend uses")
    options.add_argument("--try", dest="only_try", action="store_true", help="stop after the try, and save nothing")
    options.add_argument("--yes", action="store_true", help="do not ask, for running it without a keyboard")
    options.add_argument("--port", type=int, default=8099, help="a free port, for starting the backend once")
    options.add_argument("--backend-command", default="./mvnw -q spring-boot:run", help=argparse.SUPPRESS)
    args = options.parse_args()
    if not re.fullmatch(r"\w+", args.new) or args.new == args.old:
        sys.exit("--new must be another name, of letters, digits and _")

    env = settings()
    address = re.match(r"jdbc:mysql://([^:/?]+)(?::(\d+))?", env.get("DB_URL") or "jdbc:mysql://localhost:3306/")
    if not address or address[1] not in LOCAL:
        sys.exit("DB_URL in .env is not on this computer, so nothing was done.")
    host, port = address[1], int(address[2] or 3306)
    user, password = env.get("DB_USERNAME") or "root", env.get("DB_PASSWORD", "")
    try:
        connection = pymysql.connect(host="127.0.0.1", port=port, user=user, password=password, autocommit=True)
    except pymysql.err.OperationalError as error:
        sys.exit(f"Could not sign in to MySQL with DB_USERNAME and DB_PASSWORD of .env: {error.args[1]}")

    main_name = re.sub(r".*/|\?.*", "", env.get("DB_URL") or "") or "elmistr_db"
    if args.new == main_name:
        sys.exit(f"{args.new} is the database that the backend uses now. Choose another name with --new")
    if args.old == main_name:
        sys.exit(f"{args.old} is the database that the backend uses now, not that of the old app.")
    if args.switch:
        return switch(connection, main_name, args.new, args.yes)

    if "students_activities" not in tables(connection, args.old):
        with connection.cursor() as sql:
            sql.execute("select table_schema from information_schema.tables where table_name = 'students_activities'")
            others = [row[0] for row in sql.fetchall()]
        sys.exit(f"{args.old} is not a database of the old app. " + (f"Try --old {others[0]}" if others else "No database on this computer is one."))

    print(f"1/3  Making {args.new} and its tables. This can take a few minutes ...", flush=True)
    with connection.cursor() as sql:
        sql.execute(f"create database if not exists `{args.new}` character set utf8mb4")
    url = f"jdbc:mysql://{host}:{port}/{args.new}"
    make_tables(url, args.port, args.backend_command)

    def importer(*more):
        def address_of(database):
            return f"mysql://{quote(user, safe='')}:{quote(password, safe='')}@127.0.0.1:{port}/{database}"
        return subprocess.run([sys.executable, HERE / "import_old_app.py", *more], cwd=HERE, env={**os.environ, "OLD_DB": address_of(args.old), "NEW_DB": address_of(args.new)}).returncode

    print("2/3  Trying the import. Nothing is saved yet.", flush=True)
    if importer():
        sys.exit(1)
    print(f"\nRead {HERE / 'import-report.csv'} before you go on.")
    if args.only_try:
        return
    if not args.yes and input("Save it? Type yes: ").strip().lower() != "yes":
        sys.exit("Nothing was saved.")
    print("3/3  Saving ...", flush=True)
    if importer("--apply"):
        sys.exit(1)
    switch(connection, main_name, args.new, args.yes)


if __name__ == "__main__":
    main()
