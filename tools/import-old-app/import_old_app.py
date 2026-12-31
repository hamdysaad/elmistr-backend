#!/usr/bin/env python3
"""Moves the data of the old app (AssistantAppBackend) into the database of this backend. See README.md.

The old database is only read. Everything is written in one transaction, which is undone unless --apply is given.
"""
import argparse
import csv
import hashlib
import os
import re
import sys
import uuid
from collections import Counter, defaultdict
from datetime import date, datetime, time, timedelta, timezone
from decimal import Decimal, ROUND_HALF_UP
from urllib.parse import unquote, urlparse
from zoneinfo import ZoneInfo

import bcrypt
import pymysql

EGYPT = ZoneInfo("Africa/Cairo")
DAYS = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"]  # The old app counts from 0.
ADMIN, SUPER_ADMIN, TEACHER, PARENT = 2, 1, 5, 6

# The old English name of a grade: its code, and what it is called here if it does not exist yet.
GRADES = {
    "kg 1": ("KG_1", "KG 1", "كي جي ١", 2), "kg 2": ("KG_2", "KG 2", "كي جي ٢", 4),
    "grade 1": ("PRIMARY_1", "Primary 1", "١ ابتدائي", 10), "grade 2": ("PRIMARY_2", "Primary 2", "٢ ابتدائي", 20),
    "grade 3": ("PRIMARY_3", "Primary 3", "٣ ابتدائي", 30), "grade 4": ("PRIMARY_4", "Primary 4", "٤ ابتدائي", 40),
    "grade 5": ("PRIMARY_5", "Primary 5", "٥ ابتدائي", 50), "grade 6": ("PRIMARY_6", "Primary 6", "٦ ابتدائي", 60),
    "preparatory grade 1": ("PREP_1", "Prep 1", "١ إعدادي", 70), "preparatory grade 2": ("PREP_2", "Prep 2", "٢ إعدادي", 80),
    "preparatory grade 3": ("PREP_3", "Prep 3", "٣ إعدادي", 90), "secondary grade 1": ("SEC_1", "Sec 1", "١ ثانوي", 100),
    "secondary grade 2": ("SEC_2", "Sec 2", "٢ ثانوي", 110), "secondary grade 3": ("SEC_3", "Sec 3", "٣ ثانوي", 120),
}
SUBJECTS = {
    "math": "MATH", "mathematics": "MATH", "science": "SCIENCE", "arabic": "ARABIC", "english": "ENGLISH", "physics": "PHYSICS",
    "chemistry": "CHEMISTRY", "social studies": "SOCIAL_STUDIES", "french": "FRENCH", "other": "OTHER",
    "biology": "BIOLOGY", "history": "HISTORY", "geography": "GEOGRAPHY",
}
BEHAVIORS = {0: "GREAT", 1: "GOOD", 2: "NEEDS_CARE", "GOOD": "GREAT", "ACCEPTABLE": "GOOD", "BAD": "NEEDS_CARE"}
HOMEWORK = {0: "DONE", 1: "MISSING", 2: "NOT_DONE", "FULLY_DONE": "DONE", "MISSING": "MISSING", "NOT_DONE": "NOT_DONE"}

# What is read. Only these columns are selected, so other old ones do not matter.
OLD = {
    "users": "id username name password user_type email email_verified phone_verified created_at",
    "teachers": "id user_id phone_number subject_id subscription_plan_code subscription_expire_date google_purchase_token",
    "parent": "id user_id phone email",
    "student": "id user_id phone parent_phone parent_id",
    "student_teachers": "id student_id teacher_id grade_id created_at is_archive",
    "student_groups": "id student_id group_id created_at",
    "groups_of_students": "id name is_archive created_at creator_id grade_id",
    "group_timings": "id group_id day time_from time_to",
    "sessions": "id name quiz_grade status created_at group_id time_from time_to",
    "students_activities": "id session_id student_id is_attended behavior_status behavior_notes homework_status homework_notes quiz_grade created_at",
    "grade": "id name_ar name_en ordering",
    "subjects": "id name_ar name_en",
    "subscription_plans": "plan_code student_limit",
}


class Stop(Exception):
    """Something a person has to decide first."""


# ---- Small conversions, which test_import.py checks ----

def latin(text):
    return "".join(str(int(c)) if c.isdigit() else c for c in text)


def phone_of(raw):
    """Like Identifiers.phone in the backend. Also knows Arabic digits, and 201... without the plus."""
    text = re.sub(r"[\s\-()\u200e\u200f\u202a-\u202e]", "", latin(raw or ""))
    if re.fullmatch(r"01[0125]\d{8}", text):
        text = "+2" + text
    elif re.fullmatch(r"201[0125]\d{8}", text):
        text = "+" + text
    elif text.startswith("00"):
        text = "+" + text[2:]
    return text if re.fullmatch(r"\+[1-9]\d{7,14}", text) else None


def email_of(raw):
    text = (raw or "").strip().lower()
    return text if len(text) <= 254 and re.fullmatch(r"[^@\s]+@[^@\s]+\.[^@\s]+", text) else None


def name_key(raw):
    """Like Identifiers.name in the backend: Arabic letters that people write in more than one way are the same."""
    text = re.sub("[\u064B-\u065F\u0670\u0640]", "", raw or "").translate(str.maketrans("أإآٱىة", "اااايه"))
    return re.sub(r"\s+", " ", text).strip().lower()


def names_of(raw):
    first, _, last = re.sub(r"\s+", " ", raw or "").strip().partition(" ")
    return first[:75], last[:75]


def minute_of(raw):
    """Minutes after midnight, from texts such as 17:00, 17:00:00, 5:00 PM and ٥:٠٠ م."""
    text = latin(raw or "").strip().lower().replace(".", "").replace("مساء", "pm").replace("صباحا", "am").replace("ً", "")
    text = re.sub(r"\s*م$", "pm", re.sub(r"\s*ص$", "am", text))
    found = re.fullmatch(r"(\d{1,2}):(\d{2})(?::\d{2}(?:\d+)?)?\s*(am|pm)?", text)
    if not found:
        return None
    hour, minute, half = int(found[1]), int(found[2]), found[3]
    if half:
        if not 1 <= hour <= 12:
            return None
        hour = hour % 12 + (12 if half == "pm" else 0)
    return hour * 60 + minute if (hour < 24 and minute < 60) or (hour, minute) == (24, 0) else None


def times_of(start_text, end_text):
    """The start and length in minutes, and whether the length is a guess. None without a start."""
    start, end = minute_of(start_text), minute_of(end_text)
    if start is None or start >= 1440:
        return None
    if end == 0:
        end = 1440
    if end is None or end <= start:
        return start, min(60, 1440 - start), True
    return start, end - start, False


def mark_of(score, most):
    """A mark out of 10, and whether it says exactly the same as before."""
    if score is None or not most or most <= 0:
        return None, score is None
    exact = Decimal(str(score)) * 10 / Decimal(most)
    rounded = min(10, max(0, int(exact.quantize(Decimal(1), ROUND_HALF_UP))))
    return rounded, exact == rounded


def flag(value):
    """A BIT column comes as bytes."""
    return value not in (None, 0, False, b"\x00")


def id_of(kind, old_id, moment):
    """A UUID of version 7 that is the same every time. It starts with the time, because the backend sorts by id."""
    ms = int(moment.replace(tzinfo=timezone.utc).timestamp() * 1000)
    rest = int.from_bytes(hashlib.sha256(f"old-app:{kind}:{old_id}".encode()).digest()[:10], "big")
    value = (ms & (1 << 48) - 1) << 80 | 7 << 76 | (rest >> 62 & 0xFFF) << 64 | 2 << 62 | rest & (1 << 62) - 1
    return str(uuid.UUID(int=value))


def scalar(value):
    """Enums are numbers, but can be text."""
    return int.from_bytes(value, "big") if isinstance(value, bytes) else value


class Importer:
    def __init__(self, old, new, args):
        self.old_db, self.new_db, self.args = old, new, args
        self.zone = ZoneInfo(args.old_timezone)
        self.now = datetime.now(timezone.utc).replace(tzinfo=None)
        self.today = datetime.now(EGYPT).date()
        self.problems, self.counts, self.made = [], Counter(), Counter()
        self.rows = defaultdict(list)

    # ---- Reading and writing ----

    def read(self):
        found = {}
        with self.old_db.cursor(pymysql.cursors.DictCursor) as sql:
            for table, columns in OLD.items():
                sql.execute("select column_name as c from information_schema.columns where table_schema = database() and table_name = %s", (table,))
                there = {row["c"].lower() for row in sql.fetchall()}
                missing = [c for c in columns.split() if c not in there]
                if missing:
                    raise Stop(f"The old database has no {table}.{', '.join(missing)}. Is it the right one?")
                sql.execute(f"select {', '.join(f'`{c}`' for c in columns.split())} from `{table}`")
                found[table] = list(sql.fetchall())
        return found

    def query(self, text, args=()):
        with self.new_db.cursor(pymysql.cursors.DictCursor) as sql:
            sql.execute(text, args)
            return list(sql.fetchall())

    def add(self, table, **values):
        self.rows[table].append(values)
        self.made[table] += 1

    def add_audited(self, table, moment, by=None, **values):
        self.add(table, created_at=moment, updated_at=moment, created_by=by, updated_by=by, **values)

    def write(self, table):
        rows = self.rows.pop(table, [])
        if not rows:
            return
        columns = list(rows[0])
        text = f"insert into {table} ({', '.join(columns)}) values ({', '.join(['%s'] * len(columns))})"
        with self.new_db.cursor() as sql:
            for start in range(0, len(rows), 500):
                sql.executemany(text, [tuple(row[c] for c in columns) for row in rows[start:start + 500]])

    def problem(self, kind, old_id, text):
        self.problems.append((kind, old_id, text))

    def cut(self, text, most, kind, old_id):
        text = (text or "").strip()
        if len(text) > most:
            self.problem(kind, old_id, f"a text of {len(text)} characters was cut to {most}")
        return text[:most] or None

    def utc(self, moment):
        return moment.replace(tzinfo=self.zone).astimezone(timezone.utc).replace(tzinfo=None) if moment else self.now

    def egypt(self, moment):
        return self.utc(moment).replace(tzinfo=timezone.utc).astimezone(EGYPT)

    # ---- The steps ----

    def run(self):
        if not self.query("select 1 from information_schema.columns where table_schema = database() and table_name = 'session_students' and column_name = 'behavior_note'") or not self.query("select 1 from information_schema.columns where table_schema = database() and table_name = 'users' and column_name = 'user_email'"):
            raise Stop("The new database is not up to date. Start the new backend once, so that it runs all migrations, up to V44.")
        old = self.read()
        self.old = old
        for table, rows in old.items():
            self.counts[table] = len(rows)
        self.users = {u["id"]: u for u in old["users"]}
        self.grades = self.catalog("grades", old["grade"], self.used_grades(), self.grade_code)
        self.subjects = self.catalog("subjects", old["subjects"], {t["subject_id"] for t in old["teachers"]}, self.subject_code)
        self.roles = {r["name"]: r["id"] for r in self.query("select id, name from roles")}
        self.index()
        self.accounts()
        self.students()
        self.teaching()
        self.plans()
        for table in ("grades", "subjects", "users", "user_roles", "teacher_subjects", "teacher_grades", "teaching_places", "children", "user_teachers",
                      "child_teachers", "seasons", "teaching_groups", "group_slots", "group_students", "group_sessions", "session_students", "teacher_plans", "audit_log"):
            self.write(table)
        self.check()

    def used_grades(self):
        return {r["grade_id"] for table in ("student_teachers", "groups_of_students") for r in self.old[table]}

    def grade_code(self, row):
        known = GRADES.get(name_key(row["name_en"]))
        return known or (f"OLD_{row['id']}", row["name_en"] or row["name_ar"], row["name_ar"] or row["name_en"], 500 + (row["ordering"] or 0))

    def subject_code(self, row):
        code = SUBJECTS.get(name_key(row["name_en"])) or f"OLD_{row['id']}"
        return code, row["name_en"], row["name_ar"], 100 + row["id"]

    def catalog(self, table, rows, used, code_of):
        """The code of each old id. Those that people use and that are not here yet are added."""
        there = {r["code"]: r for r in self.query(f"select code, deleted_at from {table}")}
        codes = {}
        for row in rows:
            code, name_en, name_ar, order = code_of(row)
            codes[row["id"]] = code
            if row["id"] not in used:
                continue
            if code not in there:
                there[code] = {"deleted_at": None}
                self.add_audited(table, self.now, id=id_of(table, code, self.now), code=code, name_en=(name_en or code)[:50], name_ar=(name_ar or code)[:50], sort_order=order, active=True)
                self.problem(table, row["id"], f"added {code} to the list of {table}")
            elif there[code]["deleted_at"]:
                self.problem(table, row["id"], f"{code} is used, but was deleted in the new dashboard. Restore it there")
        return codes

    def index(self):
        old = self.old
        self.teacher_of_user = {t["user_id"]: t for t in old["teachers"] if t["user_id"] in self.users}
        self.groups = {}
        for group in old["groups_of_students"]:
            if group["creator_id"] in self.teacher_of_user:
                self.groups[group["id"]] = group
            else:
                self.problem("group", group["id"], "left out, because its creator is not a teacher")
        self.sessions = defaultdict(list)
        for session in sorted(old["sessions"], key=lambda s: (s["created_at"] or datetime.min, s["id"])):
            if session["group_id"] in self.groups:
                self.sessions[session["group_id"]].append(session)
            else:
                self.problem("session", session["id"], "left out, because its group is gone or left out")
        self.activities = defaultdict(list)
        for activity in old["students_activities"]:
            self.activities[activity["session_id"]].append(activity)

    # ---- Accounts ----

    def was_never_used(self, hashed, phones):
        """The old app gave parents their phone number as password. Anyone could guess it, so such an account starts anew."""
        if not hashed or not hashed.startswith("$2"):
            return True
        return any(bcrypt.checkpw(p.encode()[:72], hashed.encode()) for p in phones if p)

    def accounts(self):
        busy = {g["creator_id"] for g in self.groups.values() if self.sessions[g["id"]]}
        # One number or email can be of a teacher and of a parent, each with their own account and password, like in the old app.
        people, teacher_phones, by_phone, teacher_emails, by_email = {}, {}, {}, {}, {}
        self.account_of_teacher, self.account_of_parent = {}, {}

        def claim(table, value, person, kind, old_id):
            if value and value in table and table[value] is not person:
                self.problem(kind, old_id, f"has the same {'phone' if table is teacher_phones else 'email'} as another account, which keeps it")
                return None
            if value:
                table[value] = person
            return value

        # Teachers with sessions first, so they keep a phone number that two teachers gave.
        for teacher in sorted(self.teacher_of_user.values(), key=lambda t: (t["user_id"] not in busy, self.users[t["user_id"]]["created_at"] or self.now, t["id"])):
            user = self.users[teacher["user_id"]]
            first, last = names_of(user["name"])
            created = self.utc(user["created_at"])
            hashed = user["password"] if (user["password"] or "").startswith("$2") else None
            person = dict(id=id_of("user", user["id"], created), created=created, first=first or "Teacher", last=last, roles={"TEACHER"}, password=hashed,
                          status="ACTIVE" if user["id"] in busy else "PENDING_APPROVAL", invited=None, grade=None)
            person["phone"] = claim(teacher_phones, phone_of(teacher["phone_number"]) or phone_of(user["username"]), person, "teacher", user["id"])
            person["email"] = claim(teacher_emails, email_of(user["email"]) or email_of(user["username"]), person, "teacher", user["id"])
            person["email_verified"] = bool(person["email"]) and person["email"] == email_of(user["email"]) and flag(user["email_verified"])
            person["phone_verified"] = bool(person["phone"]) and flag(user["phone_verified"])
            if not person["phone"] and not person["email"]:
                self.problem("teacher", user["id"], "has no usable phone or email, so cannot sign in until an admin adds one")
            people[person["id"]] = person
            self.account_of_teacher[teacher["id"]] = person
        wrote = defaultdict(set)
        for student in self.old["student"]:
            wrote[student["parent_id"]].add((student["parent_phone"] or "").strip())
        for parent in sorted(self.old["parent"], key=lambda p: p["id"]):
            phone, user = phone_of(parent["phone"]), self.users.get(parent["user_id"])
            email = email_of(parent["email"]) or email_of(user["email"]) if user else None
            if not phone and (not email or email in by_email):
                self.problem("parent", parent["id"], "left out, because the phone number is not valid and there is no email of their own")
                continue
            if phone and phone in by_phone:
                person = by_phone[phone]
                self.account_of_parent[parent["id"]] = person
                self.problem("parent", parent["id"], "is there twice with the same phone. They are one account now")
                continue
            created = self.utc(user["created_at"]) if user else self.now
            hashed = user["password"] if user else None
            unused = self.was_never_used(hashed, {parent["phone"], user and user["username"], phone, *wrote[parent["id"]]})
            first, last = ("", "") if unused else names_of(user["name"])
            person = dict(id=id_of("user", parent["user_id"] or parent["id"], created), created=created, first=first, last=last, roles={"USER"}, status="ACTIVE",
                          password=None if unused else hashed, invited=created if unused else None, grade=None, phone=phone)
            if phone:
                by_phone[phone] = person
            else:
                self.problem("parent", parent["id"], "has no valid phone number, so signs in with the email")
                # An invited account is taken over with a code to its phone, which this one cannot get. A new password can be sent to the email.
                unused, person["invited"] = False, None
            person["email"] = None if unused else claim(by_email, email, person, "parent", parent["id"])
            person["email_verified"] = bool(person["email"]) and person["email"] == email_of(user["email"]) and flag(user["email_verified"])
            person["phone_verified"] = not unused and flag(user["phone_verified"])
            people[person["id"]] = person
            self.account_of_parent[parent["id"]] = person
            self.made["parents who never used the app, and take over the account by signing up"] += unused
        self.people, self.by_phone, self.teacher_phones = people, by_phone, teacher_phones
        for user in self.users.values():
            if user["user_type"] in (ADMIN, SUPER_ADMIN):
                self.problem("admin", user["id"], "left out. Create admins in the new dashboard")

    def invite(self, phone, created, name=None, grade=None):
        first, last = names_of(name)
        person = dict(id=id_of("invited", phone, created), created=created, first=first, last=last, roles={"USER"}, status="ACTIVE", password=None,
                      invited=created, grade=grade, phone=phone, email=None, email_verified=False, phone_verified=False)
        self.people[person["id"]] = self.by_phone[phone] = person
        return person

    def take_from_others(self, login, column, values):
        """Accounts that were there before lose a phone or email that is also in the old app, but keep everything else."""
        with self.new_db.cursor() as sql:
            sql.execute(f"select id from users where {login} in %s", (values,))
            for (user_id,) in sql.fetchall():
                sql.execute(f"update users set {column} = null, {column}_verified = false where id = %s", (user_id,))
                self.problem("account that was there", user_id, f"lost its {column}, because the account from the old app has it now")
                sql.execute("select 1 from users u join user_roles h on h.user_id = u.id join roles r on r.id = h.role_id where u.id = %s and u.phone is null and u.email is null and r.name not in ('TEACHER', 'USER')", (user_id,))
                if sql.fetchone():
                    raise Stop(f"An admin or center account would lose its only {column}. Give it another one first.")

    def write_accounts(self):
        for column, wanted in (("teacher_phone", self.teacher_phones), ("user_phone", self.by_phone), 
                               *((f"{role.lower()}_email", {p["email"] for p in self.people.values() if role in p["roles"]}) for role in ("TEACHER", "USER"))):
            taken = [r[column] for r in self.query(f"select {column} from users where {column} is not null") if r[column] in wanted]
            login, column = column, column.split("_")[-1]
            if taken and self.args.take_logins:
                self.take_from_others(login, column, taken)
            elif taken:
                raise Stop(f"{len(taken)} accounts of the new database have a {column} that is also in the old one. Import into a database without them, or change them first:\n  " + "\n  ".join(sorted(taken)[:20]))
        for p in self.people.values():
            self.add("users", id=p["id"], first_name=p["first"], last_name=p["last"], email=p["email"], email_verified=p["email_verified"], phone=p["phone"],
                     phone_verified=p["phone_verified"], password_hash="{bcrypt}" + p["password"] if p["password"] else None, status=p["status"], grade=p["grade"],
                     invited_at=p["invited"], taking_new_students=True, in_teacher_app="TEACHER" in p["roles"], in_user_app="USER" in p["roles"], created_at=p["created"], updated_at=p["created"])
            for role in sorted(p["roles"]):
                self.add("user_roles", user_id=p["id"], role_id=self.roles[role])
            self.add("audit_log", kind="USER", record_id=p["id"], action="CREATED", actor_id=None, happened_at=p["created"], changes="[]")

    # ---- Students ----

    def students(self):
        """Each becomes a child of their parent. One without a parent but with a phone number becomes a user who studies."""
        links, seats = defaultdict(list), defaultdict(list)
        for link in self.old["student_teachers"]:
            links[link["student_id"]].append(link)
        for seat in self.old["student_groups"]:
            seats[seat["student_id"]].append(seat)
        self.came_to = defaultdict(list)
        for session in sorted((s for s in self.old["sessions"] if s["created_at"]), key=lambda s: s["created_at"]):
            for activity in self.activities[session["id"]]:
                self.came_to[activity["student_id"]].append(session["group_id"])
        self.student, children = {}, {}
        for old in sorted(self.old["student"], key=lambda s: s["id"]):
            user = self.users.get(old["user_id"])
            name = (user["name"] if user else "") or ""
            if not name.strip():
                self.problem("student", old["id"], "has no name, and is called Student now")
                name = "Student"
            created = self.utc(user["created_at"]) if user else self.now
            grade = self.grade_of(old, links[old["id"]], seats[old["id"]])
            if not grade:
                self.problem("student", old["id"], "left out, because no grade is known")
                continue
            parent = self.account_of_parent.get(old["parent_id"])
            if not parent and (phone := phone_of(old["parent_phone"])):
                parent = self.by_phone.get(phone) or self.invite(phone, created)
            own = None if parent else phone_of(old["phone"])
            if own and own not in self.by_phone:
                person = self.invite(own, created, name, grade)
                self.student[old["id"]] = dict(kind="USER", id=person["id"], name=" ".join(names_of(name)).strip())
                continue
            parent = parent or self.by_phone.get(own)
            if not parent:
                self.problem("student", old["id"], "left out, because neither the parent nor the student has a valid phone number")
                continue
            key = parent["id"], name_key(name)
            if key in children:
                self.problem("student", old["id"], "is there twice under one parent with the same name. They are one child now")
                children[key]["moments"].append((self.latest(links[old["id"]]), grade))
            else:
                first, last = names_of(name)
                children[key] = dict(id=id_of("child", old["id"], created), user=parent["id"], first=first, last=last, created=created, moments=[(self.latest(links[old["id"]]), grade)])
            child = children[key]
            self.student[old["id"]] = dict(kind="CHILD", id=child["id"], name=f"{child['first']} {child['last']}".strip())
        self.write_accounts()
        for c in children.values():
            self.add_audited("children", c["created"], id=c["id"], user_id=c["user"], first_name=c["first"], last_name=c["last"], grade=max(c["moments"], key=lambda m: m[0])[1], school_type=None)
            self.add("audit_log", kind="CHILD", record_id=c["id"], action="CREATED", actor_id=None, happened_at=c["created"], changes="[]")
        self.learns_with = set()
        for link in self.old["student_teachers"]:
            if not flag(link["is_archive"]) and link["teacher_id"] in self.account_of_teacher and link["student_id"] in self.student:
                self.join_teacher(self.student[link["student_id"]], self.account_of_teacher[link["teacher_id"]]["id"])

    @staticmethod
    def latest(links):
        return max(((not flag(l["is_archive"]), l["created_at"] or datetime.min, l["id"]) for l in links), default=(False, datetime.min, 0))

    def grade_of(self, student, links, seats):
        with_grade = [l for l in links if l["grade_id"] in self.grades]
        if with_grade:
            return self.grades[max(with_grade, key=lambda l: self.latest([l]))["grade_id"]]
        groups = [self.groups[s["group_id"]] for s in sorted(seats, key=lambda s: s["id"]) if s["group_id"] in self.groups]
        # A teacher may have removed the student since. Then the sessions still tell the group.
        groups = [self.groups[g] for g in self.came_to[student["id"]] if g in self.groups] + groups
        return next((self.grades[g["grade_id"]] for g in reversed(groups) if g["grade_id"] in self.grades), None)

    def join_teacher(self, student, teacher_id):
        if (student["id"], teacher_id) in self.learns_with or student["id"] == teacher_id:
            return
        self.learns_with.add((student["id"], teacher_id))
        kind = student["kind"].lower()
        self.add(f"{kind}_teachers", **{f"{kind}_id": student["id"], "teacher_id": teacher_id})

    # ---- Seasons, groups and sessions ----

    def year_of(self, day):
        """The year in which its school year starts."""
        return day.year if (day.month, day.day) >= self.args.year_starts else day.year - 1

    def start_of(self, year):
        return date(year, *self.args.year_starts)

    def teaching(self):
        timings, members, current = defaultdict(list), defaultdict(list), self.year_of(self.today)
        for timing in sorted(self.old["group_timings"], key=lambda t: t["id"]):
            timings[timing["group_id"]].append(timing)
        for seat in sorted(self.old["student_groups"], key=lambda s: s["id"]):
            members[seat["group_id"]].append(seat)
        self.seasons, copies, taught = {}, defaultdict(list), defaultdict(set)
        for group in self.groups.values():
            teacher = self.account_of_teacher[self.teacher_of_user[group["creator_id"]]["id"]]["id"]
            grade = self.grades.get(group["grade_id"]) or self.grade_of_members(members[group["id"]])
            if not grade:
                self.problem("group", group["id"], f"left out with {len(self.sessions[group['id']])} sessions, because no grade is known")
                continue
            taught[teacher].add(grade)
            held = defaultdict(list)
            for session in self.sessions[group["id"]]:
                held[self.year_of(self.egypt(session["created_at"]).date())].append(session)
            open_now = not flag(group["is_archive"])
            years = set(held) | ({current} if open_now else set()) or {self.year_of(self.egypt(group["created_at"]).date())}
            self.made["groups that are in more than one season"] += len(years) > 1
            for year in years:
                is_now = open_now and year == current
                copies[teacher, year].append(dict(old=group, grade=grade, sessions=held[year], now=is_now, id=None, members=members[group["id"]] if is_now or not held[year] else [],
                                                  last=max((s["created_at"] or datetime.min for s in held[year]), default=datetime.min)))
        for link in self.old["student_teachers"]:
            if link["teacher_id"] in self.account_of_teacher and link["grade_id"] in self.grades and not flag(link["is_archive"]):
                taught[self.account_of_teacher[link["teacher_id"]]["id"]].add(self.grades[link["grade_id"]])
        for old_id, teacher in self.account_of_teacher.items():
            for grade in sorted(taught[teacher["id"]]):
                self.add("teacher_grades", user_id=teacher["id"], grade=grade)
            row = next(t for t in self.old["teachers"] if t["id"] == old_id)
            if row["subject_id"] in self.subjects:
                self.add("teacher_subjects", user_id=teacher["id"], subject=self.subjects[row["subject_id"]])
            if taught[teacher["id"]]:
                self.add_audited("teaching_places", teacher["created"], teacher["id"], id=id_of("place", old_id, teacher["created"]), user_id=teacher["id"], place="OTHER")
        for (teacher, year), groups in sorted(copies.items(), key=lambda c: (c[0][1], c[0][0])):
            self.season(teacher, year, sorted(groups, key=lambda g: (g["now"], g["last"], g["old"]["id"]), reverse=True), timings)

    def grade_of_members(self, seats):
        links = Counter(self.grades[l["grade_id"]] for s in seats for l in self.old["student_teachers"] if l["student_id"] == s["student_id"] and l["grade_id"] in self.grades)
        return links.most_common(1)[0][0] if links else None

    def season(self, teacher, year, groups, timings):
        start = self.start_of(year)
        begins = datetime.combine(start, time(), EGYPT).astimezone(timezone.utc).replace(tzinfo=None)
        season = id_of("season", f"{teacher}:{year}", begins)
        end = self.start_of(year + 1) - timedelta(days=1)
        self.add_audited("seasons", min(begins, self.now), teacher, id=season, teacher_id=teacher, start_date=start, end_date=end)
        used, seat_of = [], {}
        for group in groups:
            old = group["old"]
            created = min(max(self.utc(old["created_at"]), begins), self.now)
            group["id"] = id_of("group", f"{old['id']}:{year}", created)
            seats, students = self.sessions_of(group, teacher)
            for seat in group["members"]:
                if student := self.student.get(seat["student_id"]):
                    students.setdefault((student["kind"], student["id"]), (student, self.utc(seat["created_at"]), None))
                else:
                    self.problem("group", old["id"], f"student {seat['student_id']} is not in it any more, because they were left out")
            if group["now"]:
                now_in = {self.student[s["student_id"]]["id"] for s in group["members"] if s["student_id"] in self.student}
                for key in students:
                    if key[1] not in now_in:
                        student, joined, last = students[key]
                        seats.append((student, joined, last or self.now))
                students = {key: value for key, value in students.items() if key[1] in now_in}
            staying = 0
            for key, (student, joined, last) in students.items():
                if key in seat_of:
                    # A student is in at most one group of a teacher in a season. The groups come from the latest used.
                    if group["now"]:
                        self.problem("group", old["id"], f"student {student['id']} is also in {seat_of[key]!r} of the same teacher, and stays only there")
                    seats.append((student, joined, last or self.now))
                else:
                    seat_of[key] = (old["name"] or "").strip()
                    staying += 1
                    seats.append((student, joined, None))
                    if group["now"]:
                        self.join_teacher(student, teacher)
            name = self.cut(old["name"], 100, "group", old["id"]) or "Group"
            self.add_audited("teaching_groups", created, teacher, id=group["id"], season_id=season, teacher_id=teacher, name=name, grade=group["grade"], place="OTHER",
                             center_id=None, seats=max(staying, self.args.seats if group["now"] else 1), kept=True)
            for student, joined, left in seats:
                joined = min(max(joined, begins), self.now)
                self.add_audited("group_students", joined, teacher, id=id_of("seat", f"{group['id']}:{student['id']}", joined), group_id=group["id"],
                                 user_id=student["id"] if student["kind"] == "USER" else None, child_id=student["id"] if student["kind"] == "CHILD" else None,
                                 pays_for="ONE_SESSION", paid_in_cash=False, left_at=left, in_group=None if left else True)
            self.slots(group, season, timings[old["id"]], used)

    def slots(self, group, season, timings, used):
        old_id = group["old"]["id"]
        added = 0
        for timing in timings:
            times = times_of(timing["time_from"], timing["time_to"])
            day = timing["day"]
            if not times or day is None or not 0 <= day <= 6:
                if group["now"]:
                    self.problem("group", old_id, f"a time could not be read: day {day}, {timing['time_from']!r} to {timing['time_to']!r}. The teacher has to add it again")
                continue
            start, minutes, guessed = times
            if group["now"]:
                if guessed:
                    self.problem("group", old_id, f"the end of {DAYS[day]} {timing['time_from']!r} is not after its start, so it takes {minutes} minutes now")
                clash = next((name for d, s, m, name in used if d == day and s < start + minutes and start < s + m), None)
                if clash is not None:
                    self.problem("group", old_id, f"{DAYS[day]} {timing['time_from']!r} is at the time of {clash!r} of the same teacher, so only that group keeps it")
                    continue
                used.append((day, start, minutes, group["old"]["name"]))
            added += 1
            self.add("group_slots", id=id_of("slot", f"{group['id']}:{timing['id']}", self.now), season_id=season, group_id=group["id"], weekday=DAYS[day], only_on=None, start_minute=start, minutes=minutes)
        if group["now"] and not added:
            self.problem("group", old_id, "has no weekly time, so no session can be started until the teacher adds one")

    def sessions_of(self, group, teacher):
        """Adds them, and says who was in one: when they first came, and the last time."""
        students = {}
        for session in group["sessions"]:
            local = self.egypt(session["created_at"])
            started = self.utc(session["created_at"])
            times = times_of(session["time_from"], session["time_to"])
            start, minutes, _ = times or (local.hour * 60 + local.minute, min(60, 1440 - local.hour * 60 - local.minute), True)
            if scalar(session["status"]) != 1:
                self.problem("session", session["id"], "was never ended, and counts as ended now")
            ended = min(started + timedelta(minutes=minutes), self.now)
            session_id = id_of("session", session["id"], started)
            rows, most, seen = [], scalar(session["quiz_grade"]) or 0, set()
            for activity in sorted(self.activities[session["id"]], key=lambda a: a["id"]):
                student = self.student.get(activity["student_id"])
                if not student:
                    self.made["results left out with their student"] += 1
                    continue
                if student["id"] in seen:
                    self.problem("session", session["id"], f"student {student['id']} is in it twice. Only the first result is kept")
                    continue
                seen.add(student["id"])
                key = student["kind"], student["id"]
                first = students[key][1] if key in students else started
                students[key] = student, first, ended
                mark, same = mark_of(activity["quiz_grade"], most)
                note = None if same else f"Old app: quiz {activity['quiz_grade']:g} of {most}"
                self.made["quiz marks that were rounded, with the old one in the teacher's note"] += note is not None
                attended = activity["is_attended"]
                self.made["students without attendance in a session"] += attended is None
                rows.append(dict(id=id_of("result", activity["id"], started), session_id=session_id, user_id=student["id"] if student["kind"] == "USER" else None,
                                 child_id=student["id"] if student["kind"] == "CHILD" else None, full_name=student["name"], pays_for="ONE_SESSION", price_per_session=None,
                                 attendance=None if attended is None else "PRESENT" if flag(attended) else "ABSENT", note=note, mark=mark, behavior=BEHAVIORS.get(scalar(activity["behavior_status"])),
                                 homework_status=HOMEWORK.get(scalar(activity["homework_status"])), homework_note=self.cut(activity["homework_notes"], 500, "result", activity["id"]),
                                 behavior_note=self.cut(activity["behavior_notes"], 500, "result", activity["id"])))
            has_marks = any(r["mark"] is not None for r in rows)
            # Parents saw everything at once in the old app, so the report counts as sent.
            self.add_audited("group_sessions", started, teacher, id=session_id, group_id=group["id"], session_date=local.date(), start_minute=start, minutes=minutes, started_at=started,
                             ended_at=ended, quiz_title="Quiz" if has_marks else None, topic=self.cut(session["name"], 200, "session", session["id"]), report_sent_at=ended)
            for row in rows:
                self.add_audited("session_students", started, teacher, **row)
        return [], students

    # ---- Plans ----

    def plans(self):
        limits = {p["plan_code"]: p["student_limit"] for p in self.old["subscription_plans"]}
        new = {p["code"]: p["max_students"] for p in self.query("select code, max_students from plans")}
        for teacher in self.old["teachers"]:
            person, code, until = self.account_of_teacher.get(teacher["id"]), teacher["subscription_plan_code"], teacher["subscription_expire_date"]
            if not person or not code or code == "FREE" or not until:
                continue
            last_day = self.egypt(until).date()
            if last_day < self.today:
                continue
            limit = limits.get(code) or 0
            plan = next(c for c in ("START", "PLUS", "PRO", "MAX") if new[c] is None or new[c] >= limit)
            self.add_audited("teacher_plans", self.now, id=id_of("plan", teacher["id"], self.now), teacher_id=person["id"], plan=plan, period="MONTH", price=0, start_date=self.today, end_date=last_day)
            self.problem("teacher", teacher["user_id"], f"has {plan} until {last_day} instead of {code}" + (". It was bought in Google Play, which may renew it" if teacher["google_purchase_token"] else ""))

    # ---- Afterwards ----

    def check(self):
        """What the backend counts on, but the database does not refuse. Looks at the whole database."""
        for text, query in {
            "students in two groups of a teacher in one season": "select 1 from group_students s join teaching_groups g on g.id = s.group_id where s.left_at is null group by g.season_id, g.teacher_id, coalesce(s.child_id, s.user_id) having count(*) > 1",
            "groups with more students than seats": "select 1 from teaching_groups g join group_students s on s.group_id = g.id and s.left_at is null group by g.id, g.seats having count(*) > g.seats",
            "sessions outside their season": "select 1 from group_sessions x join teaching_groups g on g.id = x.group_id join seasons s on s.id = g.season_id where x.session_date not between s.start_date and s.end_date",
            "seasons of one teacher that overlap": "select 1 from seasons a join seasons b on a.teacher_id = b.teacher_id and a.id < b.id and a.start_date <= b.end_date and b.start_date <= a.end_date where a.deleted_at is null and b.deleted_at is null",
            "times of one teacher that overlap in an open season": "select 1 from group_slots a join group_slots b on a.season_id = b.season_id and a.id < b.id and a.weekday = b.weekday and a.start_minute < b.start_minute + b.minutes and b.start_minute < a.start_minute + a.minutes join seasons s on s.id = a.season_id where s.teacher_id is not null and s.end_date >= curdate() and a.group_id <> b.group_id and a.only_on is null and b.only_on is null and a.deleted_at is null and b.deleted_at is null",
            "accounts without a role": "select 1 from users u where not exists (select 1 from user_roles r where r.user_id = u.id)",
        }.items():
            found = len(self.query(query))
            if found:
                raise Stop(f"The result is not right: {found} {text}. Nothing was saved.")
        kept = self.made["session_students"] + self.made["results left out with their student"]
        twice = sum("is in it twice" in p[2] for p in self.problems)
        orphans = sum(len(self.activities[s["id"]]) for s in self.old["sessions"] if s["group_id"] not in self.groups) + self.lost_with_groups()
        if kept + twice + orphans != self.counts["students_activities"]:
            raise Stop(f"{self.counts['students_activities']} results were read, but {kept + twice + orphans} are accounted for. Nothing was saved.")

    def lost_with_groups(self):
        gone = {p[1] for p in self.problems if p[0] == "group" and p[2].startswith("left out with")}
        return sum(len(self.activities[s["id"]]) for g in gone for s in self.sessions[g])

    def report(self, path):
        with open(path, "w", newline="", encoding="utf-8-sig") as file:
            csv.writer(file).writerows([("What", "Old id", "What happened"), *self.problems])
        print("\nRead from the old app")
        for name in OLD:
            print(f"  {self.counts[name]:>8}  {name}")
        print("\nMade for the new one")
        for name, count in self.made.items():
            if count:
                print(f"  {count:>8}  {name}")
        print(f"\n{len(self.problems)} things to know, in {path}")
        for text, count in Counter((p[0], re.sub(r"[0-9a-f]{8}-[0-9a-f-]{27}|'[^']*'|\d+", "…", p[2])) for p in self.problems).most_common():
            print(f"  {count:>8}  {text[0]}: {text[1]}")


def connect(variable, read_only=False):
    raw = os.environ.get(variable)
    if not raw:
        raise Stop(f"Set {variable}, such as mysql://user:password@localhost:3306/name. Special characters in the password must be encoded, such as %40 for @.")
    url = urlparse(raw)
    if url.scheme != "mysql" or not url.path.strip("/"):
        raise Stop(f"{variable} must look like mysql://user:password@host:3306/name")
    connection = pymysql.connect(host=url.hostname, port=url.port or 3306, user=unquote(url.username or ""), password=unquote(url.password or ""),
                                 database=url.path.strip("/"), charset="utf8mb4", autocommit=False)
    with connection.cursor() as sql:
        sql.execute("set time_zone = '+00:00'")
        if read_only:
            sql.execute("set session transaction read only")
            sql.execute("start transaction with consistent snapshot")
    return connection


def month_and_day(text):
    try:
        found = datetime.strptime(f"2001-{text}", "%Y-%m-%d")
        return found.month, found.day
    except ValueError:
        raise argparse.ArgumentTypeError("must look like 08-01")


def main():
    options = argparse.ArgumentParser(description="Moves the data of the old app into the new database. Saves nothing without --apply.")
    options.add_argument("--apply", action="store_true", help="save the result")
    options.add_argument("--year-starts", type=month_and_day, default=(8, 1), metavar="MM-DD", help="the first day of a season (default 08-01)")
    options.add_argument("--old-timezone", default="UTC", help="the time zone of the server that ran the old app (default UTC, as on Heroku)")
    options.add_argument("--seats", type=int, default=30, help="the seats of a current group with fewer students (default 30)")
    options.add_argument("--take-logins", action="store_true", help="accounts that are there lose a phone or email that is also in the old app (default: stop)")
    options.add_argument("--report", default="import-report.csv", help="where to write what was changed or left out")
    args = options.parse_args()
    try:
        old, new = connect("OLD_DB", read_only=True), connect("NEW_DB")
        importer = Importer(old, new, args)
        try:
            importer.run()
        except BaseException:
            new.rollback()
            raise
        importer.report(args.report)
        if args.apply:
            new.commit()
            print("\nSaved.")
        else:
            new.rollback()
            print("\nThis was only a try. Nothing was saved. Add --apply to save.")
    except Stop as stop:
        sys.exit(f"\nStopped, and nothing was saved. {stop}")


if __name__ == "__main__":
    main()
