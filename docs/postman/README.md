# Postman collection

Every endpoint of the backend, with its test cases: 289 endpoints and about 1,770 requests.

| File | What it is |
|---|---|
| `elmistr.postman_collection.json` | The requests and their tests |
| `local.postman_environment.json`, `dev.postman_environment.json` | The address of each server. The passwords are empty |
| `local.private.postman_environment.json` | Not in git: your own copy with the passwords filled in. Any file named `*.private.postman_environment.json` is ignored |
| `files/` | A picture and a PDF, for the uploads |

**Only run it on a server with test data, never on one with real users.** Each run makes new accounts, a center and bookings. It deletes what it can and suspends the accounts, but they stay in the database.

## In Postman

1. Import the collection and both environments.
2. Choose an environment and fill in its values. Keep them in Postman: do not commit them.
   - `adminEmail`, `adminPassword`: a super admin.
   - `otpCode`: the value of `OTP_FIXED_CODE` on that server. Without a fixed code the accounts cannot be made.
3. In the settings of Postman, set the working directory to this folder, so that the uploads find `files/`.
4. Run the whole collection, in its order. The first folder signs in, and later requests use the ids of earlier ones. To try single requests, first run folders 01 to 14. Folder 15 needs no other folder.

## In a terminal

From this folder. It takes less than a minute:

```sh
npx newman run elmistr.postman_collection.json -e local.postman_environment.json \
  --env-var adminEmail=... --env-var adminPassword=... --env-var otpCode=...
```

## What is in it

- **01 to 14, flows.** What works and what the rules refuse, by subject: accounts, centers, teacher approval, children, seasons and groups, sessions, finding a teacher, bookings and refunds, plans and renewals, the center app and the admin pages.
- **15, booking journey.** One lesson from beginning to end: a parent finds a teacher nearby, asks for a place, the teacher accepts and gets the cash, starts the session, takes attendance, sends the report and ends it. It also runs alone, with only the admin's email and password.
- **16, access and input checks.** For each endpoint: not signed in (401), without the permission (403), bad input (400) and an unknown id (404).
- **17, delete and restore.** Runs last.

Every answer is also checked for its shape: `success`, `code`, `message`, `data` and `errors`.

## What it cannot test

- **Real money:** paying online, buying a plan in a store, and messages from Paymob, Google or Apple that are really theirs. Only the refusals are tested.
- **Social sign-in** that works, because it needs a real account.
- **Things that need days to pass:** a late payment, more time for it, freeing its seat, and a plan that ends by itself.
- **Limits of the plans,** such as `PLAN_FULL`. They count for all teachers at once, so the collection does not switch them on.
- **Sending a test message** with a code provider, because it could reach a real phone.

The automatic tests of the backend cover most of these.

Settings that all users share (prices, permissions, providers and stores) are read and written back unchanged.
