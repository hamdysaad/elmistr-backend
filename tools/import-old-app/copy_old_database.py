"""Copies the old app's database to this computer, for run_local.py to import. Only the tables and columns that the import reads.

Reads the address, name and password from the settings of the old project, and never prints them. The old database is only
read, in a read-only transaction, so that all tables are from the same moment.
"""
import argparse
import re
import ssl
import sys
from pathlib import Path
from urllib.parse import unquote, urlparse

import pymysql
from pymysql.converters import encoders

from import_old_app import OLD
from run_local import LOCAL, settings, tables

SETTINGS = Path.home() / "IdeaProjects/AssistantAppBackend/src/main/resources/application-prod.properties"
ROWS = 1000
INTERRUPTED = 1317


def old_login(file):
    found = {}
    for line in file.read_text(encoding="utf-8").splitlines():
        key, sign, value = line.partition("=")
        if sign and not key.lstrip().startswith(("#", "!")):
            found[key.strip()] = value.strip()
    url = urlparse(re.sub("^jdbc:", "", found.get("spring.datasource.url", "")))
    login = {
        "host": url.hostname,
        "port": url.port or 3306,
        "user": found.get("spring.datasource.username") or unquote(url.username or ""),
        "password": found.get("spring.datasource.password") or unquote(url.password or ""),
        "database": url.path.strip("/"),
    }
    if not all(login.values()) or "${" in login["user"] + login["password"]:
        sys.exit(f"{file} has no full address, name and password of a database.")
    return login


def connect_old(login):
    encrypted = ssl.create_default_context()
    encrypted.check_hostname = False  # Amazon signs its databases with a certificate of its own.
    encrypted.verify_mode = ssl.CERT_NONE
    try:
        # Without decoders every value stays the text that MySQL sent, so nothing is rounded or changed.
        old = pymysql.connect(**login, ssl=encrypted, conv=encoders, charset="utf8mb4", connect_timeout=30, read_timeout=300)
    except pymysql.err.MySQLError as error:
        sys.exit(f"Could not open the old database (error {error.args[0]}). It may be gone, block this network, or have a new password.")
    with old.cursor() as sql:
        sql.execute("set session time_zone = '+00:00'")
        sql.execute("set session transaction isolation level repeatable read")
        sql.execute("start transaction with consistent snapshot, read only")
    return old


def read_page(old, question, args):
    for tries_left in (3, 2, 1, 0):
        try:
            with old.cursor() as sql:
                sql.execute(question, args)
                return sql.fetchall()
        except pymysql.err.OperationalError as error:
            if error.args[0] != INTERRUPTED or not tries_left:
                sys.exit(f"The old database stopped answering (error {error.args[0]}). Nothing was kept. Run this again.")


def copy_table(old, new, table):
    """Reads short pages in the order of the key, because the host stops long questions."""
    wanted = OLD[table.lower()].split()
    key = wanted[0]
    there = {row[0].lower(): row for row in read_page(old, f"show columns from `{table}`", ())}
    missing = [c for c in wanted if c not in there]
    if missing:
        sys.exit(f"The old database has no {table}.{', '.join(missing)}. Is it the right one?")
    expected = int(read_page(old, f"select count(*) from `{table}`", ())[0][0])
    names = ", ".join(f"`{c}`" for c in wanted)
    copied, last = 0, None
    with new.cursor() as write:
        write.execute(f"create table `{table}` ({', '.join(f'`{c}` {there[c][1]} null' for c in wanted)})")
        while True:
            after = f"where `{key}` > %s" if last is not None else ""
            rows = read_page(old, f"select {names} from `{table}` {after} order by `{key}` limit {ROWS}", (last,) if after else ())
            if not rows:
                break
            write.executemany(f"insert into `{table}` ({names}) values ({', '.join(['%s'] * len(wanted))})", rows)
            copied, last = copied + len(rows), rows[-1][0]
            if copied % (10 * ROWS) == 0:
                print(f"{copied:>9}  of {expected} {table} ...", flush=True)
        new.commit()
        write.execute(f"select count(*) from `{table}`")
        kept = write.fetchone()[0]
    if not expected == copied == kept:
        sys.exit(f"{table}: {expected} rows in the old database, but {kept} copied. Run this again.")
    return kept


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    options.add_argument("--settings", type=Path, default=SETTINGS, help="the .properties file with the old database")
    options.add_argument("--to", default="assistant", help="the name of the copy on this computer")
    args = options.parse_args()
    if not re.fullmatch(r"\w+", args.to):
        sys.exit("--to must be a name of letters, digits and _")

    env = settings()
    address = re.match(r"jdbc:mysql://([^:/?]+)(?::(\d+))?/?(\w*)", env.get("DB_URL") or "jdbc:mysql://localhost:3306/elmistr_db")
    if not address or address[1] not in LOCAL:
        sys.exit("DB_URL in .env is not on this computer, so nothing was done.")
    if args.to == address[3]:
        sys.exit(f"{args.to} is the database that the backend uses. Choose another name with --to")
    new = pymysql.connect(host="127.0.0.1", port=int(address[2] or 3306), user=env.get("DB_USERNAME") or "root", password=env.get("DB_PASSWORD", ""), charset="utf8mb4")
    if tables(new, args.to):
        sys.exit(f"{args.to} on this computer already has tables, so nothing was done.")

    print("Opening the old database, to read only ...", flush=True)
    old = connect_old(old_login(args.settings))
    with old.cursor() as sql:
        sql.execute("show full tables where table_type = 'BASE TABLE'")
        names = [row[0] for row in sql.fetchall()]
    names = [name for name in names if name.lower() in OLD]
    if len(names) < len(OLD):
        sys.exit(f"The old database has no {', '.join(sorted(set(OLD) - {name.lower() for name in names}))}. Is it the right one?")

    part = f"{args.to}_copying"  # Gets its real name only when all of it is here.
    with new.cursor() as sql:
        sql.execute(f"drop database if exists `{part}`")
        sql.execute(f"create database `{part}` character set utf8mb4")
        sql.execute(f"use `{part}`")
        sql.execute("set session time_zone = '+00:00', foreign_key_checks = 0, unique_checks = 0, sql_mode = 'NO_AUTO_VALUE_ON_ZERO'")
    total = 0
    for name in names:
        rows = copy_table(old, new, name)
        total += rows
        print(f"{rows:>9}  {name}", flush=True)
    old.rollback()
    old.close()

    with new.cursor() as sql:
        sql.execute(f"create database if not exists `{args.to}` character set utf8mb4")
        sql.execute("rename table " + ", ".join(f"`{part}`.`{n}` to `{args.to}`.`{n}`" for n in names))
        sql.execute(f"drop database `{part}`")
    print(f"\nDone. {len(names)} tables and {total} rows are now in {args.to} on this computer. The old database was only read.")


if __name__ == "__main__":
    main()
