"""Makes a copy of the old app's data without real people in it, for a server that others can reach. All on this computer.

Names, phone numbers, emails and passwords are replaced, and the names of groups and sessions. Notes are left out. Groups, times,
attendance and marks stay. The same phone number, email or name is replaced by the same one everywhere, so the import finds the
same families. Phone numbers are from ranges reserved for films and emails are on example.com, so nothing can reach a real person.
"""
import argparse
import itertools
import random
import re
import secrets
import sys
from collections import Counter

import bcrypt
import pymysql

from import_old_app import Importer, OLD, email_of, name_key, phone_of
from run_local import LOCAL, settings

AREAS = """201 202 203 205 206 207 208 209 210 212 213 214 215 216 217 218 219 224 225 228 229 231 234 239 240 248 251 252 253 254 256 260 262 267
269 270 276 281 301 302 303 304 305 307 308 309 310 312 313 314 315 316 317 318 319 320 321 323 325 330 334 336 337 339 347 351 352 360 361
386 401 402 404 405 406 407 408 409 410 412 413 414 415 417 419 423 424 425 432 434 435 440 443 478 479 480 484""".split()
FIRST = """أحمد محمد محمود علي عمر يوسف كريم خالد مصطفى حسن حسين إبراهيم طارق ياسر سامي رامي وليد هشام عمرو باسم زياد آدم مازن سيف مروان
سارة مريم نور ملك جنى هنا سلمى فاطمة عائشة ياسمين دينا رنا هبة منى ليلى رحمة حبيبة لمى تاليا فرح شهد نادين روان هاجر أمينة إسراء آية ندى""".split()
LAST = """السيد عبدالله فؤاد نبيل شريف صلاح رشدي عثمان فهمي زكي منصور سالم الشافعي حجازي البدري رضوان شاكر النجار الحداد القاضي عاشور بدوي
غانم صبري لطفي حلمي توفيق رفعت وهبة العطار الخولي مراد جلال شوقي عزت فاروق كامل ناصر يونس داود""".split()


def rows_of(connection, database, table):
    with connection.cursor(pymysql.cursors.DictCursor) as sql:
        sql.execute(f"select * from `{database}`.`{table}`")
        return list(sql.fetchall())


class Replacer:
    """Gives every value another one, in an order that says nothing about the first."""

    def __init__(self, values, new_ones):
        values = sorted(values)
        random.SystemRandom().shuffle(values)
        self.new = dict(zip(values, new_ones))
        if len(self.new) < len(values):
            sys.exit(f"There are {len(values)} values to replace, but too few new ones.")

    def __call__(self, value):
        return self.new[value] if value else None


def disguise(old, password):
    phones = {phone_of(raw) for raw in [
        *(u["username"] for u in old["users"]), *(t["phone_number"] for t in old["teachers"]), *(p["phone"] for p in old["parent"]),
        *(s[c] for s in old["student"] for c in ("phone", "parent_phone"))]} - {None}
    emails = {email_of(raw) for raw in [*(u[c] for u in old["users"] for c in ("username", "email")), *(p["email"] for p in old["parent"])]} - {None}
    names = {name_key(u["name"]) for u in old["users"]} - {""}
    combined = [f"{a} {b} {c}" for a in FIRST for b in LAST for c in LAST if b != c]
    combined = [n for n in combined if name_key(n) not in names]
    random.SystemRandom().shuffle(combined)
    phone = Replacer(phones, (f"+1{area}55501{n:02}" for n in range(100) for area in AREAS))
    email = Replacer(emails, (f"person{n}@example.com" for n in range(1, 10 ** 6)))
    name = Replacer(names, combined)
    hashed = bcrypt.hashpw(password.encode(), bcrypt.gensalt(10)).decode()

    users = {u["id"]: u for u in old["users"]}
    wrote = {}
    for student in old["student"]:
        wrote.setdefault(student["parent_id"], set()).add((student["parent_phone"] or "").strip())
    never_used = set()
    for parent in old["parent"]:
        user = users.get(parent["user_id"])
        if user and Importer.was_never_used(None, user["password"], {parent["phone"], user["username"], phone_of(parent["phone"]), *wrote.get(parent["id"], ())}):
            never_used.add(user["id"])

    count = itertools.count(1)

    def phone_text(raw):
        return phone(phone_of(raw)) or (f"not valid {next(count)}" if (raw or "").strip() else None)

    for user in old["users"]:
        login = phone(phone_of(user["username"])) or email(email_of(user["username"]))
        user.update(name=name(name_key(user["name"])), username=login, email=email(email_of(user["email"])),
                    password=None if user["id"] in never_used or not (user["password"] or "").startswith("$2") else hashed)
    for teacher in old["teachers"]:
        teacher.update(phone_number=phone_text(teacher["phone_number"]), google_purchase_token=None)
    for parent in old["parent"]:
        parent.update(phone=phone_text(parent["phone"]), email=email(email_of(parent["email"])))
    for student in old["student"]:
        student.update(phone=phone_text(student["phone"]), parent_phone=phone_text(student["parent_phone"]))
    for number, group in enumerate(sorted(old["groups_of_students"], key=lambda g: g["id"]), 1):
        group["name"] = f"مجموعة تجريبية {number}"
    for number, session in enumerate(sorted(old["sessions"], key=lambda s: s["id"]), 1):
        session["name"] = f"حصة تجريبية {number}"
    for result in old["students_activities"]:
        result.update(behavior_notes=None, homework_notes=None)


def secrets_of(old):
    """Every personal text in it, to look for afterwards."""
    found = {name_key(u["name"]) for u in old["users"]}
    found |= {str(v).strip().lower() for t, columns in PERSONAL.items() for r in old[t] for v in (r[c] for c in columns) if v}
    found |= {phone_of(v) for v in list(found)}
    return {v for v in found if v and len(v) > 5}


PERSONAL = {"users": ("username", "name", "password", "email"), "teachers": ("phone_number", "google_purchase_token"), "parent": ("phone", "email"),
            "student": ("phone", "parent_phone"), "groups_of_students": ("name",), "sessions": ("name",), "students_activities": ("behavior_notes", "homework_notes")}


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    options.add_argument("--old", default="assistant", help="the local copy of the old database")
    options.add_argument("--password", default=secrets.token_urlsafe(9), help="the new password of everyone who had one (default: a random one, which is shown)")
    args = options.parse_args()
    new = f"{args.old}_disguised"
    env = settings()
    address = re.match(r"jdbc:mysql://([^:/?]+)(?::(\d+))?", env.get("DB_URL") or "jdbc:mysql://localhost:3306/")
    if not re.fullmatch(r"\w+", args.old) or not address or address[1] not in LOCAL:
        sys.exit("Only for a database on this computer.")
    connection = pymysql.connect(host="127.0.0.1", port=int(address[2] or 3306), user=env.get("DB_USERNAME") or "root", password=env.get("DB_PASSWORD", ""), charset="utf8mb4")
    old = {table: rows_of(connection, args.old, table) for table in OLD}
    real = secrets_of(old)
    disguise(old, args.password)

    with connection.cursor() as sql:
        sql.execute(f"drop database if exists `{new}`")
        sql.execute(f"create database `{new}` character set utf8mb4")
        for table, rows in old.items():
            sql.execute(f"create table `{new}`.`{table}` like `{args.old}`.`{table}`")
            if rows:
                columns = list(rows[0])
                text = f"insert into `{new}`.`{table}` ({', '.join(f'`{c}`' for c in columns)}) values ({', '.join(['%s'] * len(columns))})"
                for start in range(0, len(rows), 1000):
                    sql.executemany(text, [tuple(r[c] for c in columns) for r in rows[start:start + 1000]])
    connection.commit()

    # The lists of grades and subjects stay as they are. Teachers also use those words for groups.
    left = Counter(f"{table}.{column}" for table in PERSONAL for row in rows_of(connection, new, table) for column, value in row.items()
                   if isinstance(value, str) and (value.strip().lower() in real or name_key(value) in real))
    if left:
        with connection.cursor() as sql:
            sql.execute(f"drop database `{new}`")
        sys.exit(f"Some values are still the real ones, so the copy was deleted: {dict(left)}")
    print(f"Done. {new} has {sum(map(len, old.values()))} rows, and none of the {len(real)} real names, numbers, emails, passwords and notes.")
    print(f"The password of everyone who had one is now {args.password}")


if __name__ == "__main__":
    main()
