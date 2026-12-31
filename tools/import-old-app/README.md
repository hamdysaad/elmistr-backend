# Import from the old app

Moves the data of AssistantAppBackend into the database of this backend. It only reads the old database, and saves nothing without `--apply`.
Try it on copies of both databases first. Never commit the report: it is about real people.

## Run it on this computer

`./run-local.sh` does all the steps below with the local databases, and asks before it saves. It reads the password for MySQL from `.env`.
`./run-local.sh copy` first makes the database `assistant`: a copy of what the import needs from the production database in the settings of the old project, which it only reads.
It reads the database `assistant` and makes `elmistr_import`. For others: `./run-local.sh --old <name> --new <name>`.
At the end it offers to give the new database the name in `DB_URL`, so the backend uses it. The one from before is kept as `<name>_before_<time>`. To do only that later: `./run-local.sh --switch`.

## Put it on the dev server

Everyone's code can be the same there, so only a copy without real people may go to it:

```sh
.venv/bin/python disguise.py               # makes assistant_disguised on this computer, and shows the new password of everyone
.venv/bin/python import_to_dev.py          # a try, through SSH
.venv/bin/python import_to_dev.py --apply  # makes a backup on the server, and saves
```

With `--real` it takes the data of the real people instead. That is refused unless only listed addresses can open the server: see `deploy/allow-me.sh`.
With `--take-logins`, accounts that are there lose a phone or email that is also in the old app. Without it, the import stops.

What is on the server stays. It cannot run twice, because the same phone numbers would be there already.

## Run it step by step

```sh
cd tools/import-old-app
python3 -m venv .venv && . .venv/bin/activate && pip install -r requirements.txt

# A copy of the old database. mysqldump asks for the password.
mysqldump --single-transaction --set-gtid-purged=OFF -h <old host> -u <user> -p <old database> > old.sql
mysql -u root -p -e "create database old_app character set utf8mb4; create database elmistr_import character set utf8mb4"
mysql -u root -p old_app < old.sql

# Start the backend once with DB_URL=jdbc:mysql://localhost:3306/elmistr_import and without TEST_DATA_PASSWORD,
# so that it creates the tables. Then stop it.

# In a password, @ is %40 and # is %23.
export OLD_DB='mysql://root:<password>@localhost:3306/old_app'
export NEW_DB='mysql://root:<password>@localhost:3306/elmistr_import'
python3 import_old_app.py            # a try: read import-report.csv
python3 import_old_app.py --apply    # saves
```

Then start the backend with that database and look around. For the real move: stop the old backend, make a new copy, back up the new database, and run it
once more. It stops if a phone number or email is already in the new database, so it cannot run twice. Delete `old.sql` and the report afterwards.

Options: `--year-starts 08-01`, `--old-timezone UTC`, `--seats 30`. See `--help`.

## What becomes what

| Old | New |
|---|---|
| Teacher | A user with the same password. Active with at least one session, otherwise waiting for approval |
| Parent who used the app | A user with the same password |
| Parent whose password is still their phone number, or empty | An invited account: they sign up with a code to their phone, and find their children there |
| Teacher and parent with one phone number or email | Two accounts, each with its own password and data, as V43 allows |
| Student | A child of the parent. The same name twice under one parent is one child |
| Student without a parent, but with a phone number | An invited user who studies |
| Group | A group in the season of each school year in which it had sessions, and in the current one if it is not archived |
| Group times | Weekly slots. Of two at the same time, the group that was used last keeps it |
| Session | An ended session. Its name is the topic, and the report counts as sent, because parents saw everything before |
| Quiz grade | A mark out of 10. A rounded one has the old grade in the teacher's note |
| Good, acceptable, bad | `GREAT`, `GOOD`, `NEEDS_CARE`. The behavior note stays one |
| Homework status and note | `homework_status` and `homework_note`, new in V42 |
| Paid plan that has not ended | The smallest new plan with at least as many students, until the same day |

Every group gets the place `OTHER` and no price, because the old app knew neither. Parents cannot find or book a teacher until they add prices.

Left out: admins, photos, enroll and join requests, payments, notification tokens, support requests, and links.
