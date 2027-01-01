# Teacher app: endpoint contract

What each screen of the new teacher app (`TeacherAssistantApp/lib/elmistr`) sends to this backend, and what comes back.

**Host (dev server):** `https://elmistr.158.101.238.166.sslip.io`. To try the endpoints: [Swagger](https://elmistr.158.101.238.166.sslip.io/swagger-ui/index.html).

- **Screens** below lists the calls of each screen, with the screen numbers of `Elmistr-app-screens.pdf`.
- **[Endpoints](#endpoints)** has the full request, the full response and the errors of each call.
- **[What is missing](#missing)** lists the screens of the design that have no endpoint yet, for the teacher app and the parent app.

The fields come from the OpenAPI document of the backend, and the requests and responses are real calls with test data. The error examples are put together from the codes and texts of the backend. In examples, lists show at most two items, and tokens and passwords are replaced.

> This describes the code of 31 December 2026. **[screens](screens/README.md)** has the same details as one file for each screen, also for the parent app. The parent app: [parent-app-endpoints.md](parent-app-endpoints.md).

## Seasons and sessions

- A **season** is a period with a first and a last day, such as a school year. `SAVED` means that it has ended.
- A **slot** is a time in a season when the teacher can teach: every week, or on one date. It is free until a group takes it.
- A **group** belongs to a season and has one or more of its slots, and students.
- A **session** is one lesson of a slot. The teacher starts it on its day, does the activities inside it and ends it. It keeps the names, prices and time of that day.
- A season belongs to a teacher or to a center. A teacher makes their own and sees no others, except those where a center gave them a group. Those have a `center`, show only the teacher's own groups, and can only be changed by the center, in the dashboard. The teacher gives the lessons.

**The flow for a teacher**

| Step | What the teacher does | Call |
|---|---|---|
| 1 | Creates a season with a start and an end date | `POST /api/me/teacher/seasons` |
| 2 | Adds slots to the season | `POST /api/me/teacher/seasons/{id}/slots` |
| 3 | Creates a group in the season with one or more free slots | `POST /api/me/teacher/seasons/{id}/groups` |
| 4 | Puts students in the group | `PUT /api/me/teacher/groups/{id}/students` |
| 5 | On the day, starts a session in the group | `POST /api/me/teacher/groups/{id}/sessions` |
| 6 | Takes attendance inside the session | `PUT /api/me/teacher/sessions/{id}/attendance` |
| 7 | Notes quiz marks out of 10 | `PUT /api/me/teacher/sessions/{id}/quiz` |
| 8 | Notes behavior | `PUT /api/me/teacher/sessions/{id}/behavior` |
| 9 | Ends the session | `POST /api/me/teacher/sessions/{id}/end` |
| 10 | Sends the report to the parents | `PUT /api/me/teacher/sessions/{id}/report` |

Steps 6 to 8 can be in any order. Ending needs the attendance of every student. After the end, attendance, marks, behavior and the report can still be corrected until the season ends. Parents pay for bookings in cash, which the teacher marks, or online, which is marked by itself.

> **Added on 31 December 2026.** [My plan](#my-plan): how many students a teacher can have in their own groups, and what happens after a plan has ended. Groups of centers are never counted. The limits are switched off until an admin turns them on, and the new `PLAN_...` errors do not come before that.
>
> **Also added on 31 December 2026.** [Requests](#t-bookings) of parents, with [answers](#t-accept), [payments](#t-payments) and [refunds](#t-refunds).
>
> **Also added on 31 December 2026.** [Buying a plan](#plan-buy) in Google Play or the App Store, with [receipts](#plan-payments).
>
> **Also added on 31 December 2026.** [How parents pay](#t-ways): in cash, online or both. Bookings have `payWith` and `payBy`, and payments have `online`. A student whose parent chose online is in the group after accepting, but leaves it by itself (`NOT_PAID`) when nothing is paid by `payBy`: 48 hours, and never after the first lesson starts.

> **Changed on 30 December 2026.** What was called a session is now a season: `/api/me/teacher/sessions` became `/api/me/teacher/seasons`, `session` and `sessionId` in answers became `season` and `seasonId`, and the error codes changed the same way. The old paths now mean lessons. A group is now created with `slotIds` instead of `slots`. The teacher app as built still uses the old names and does not work with this version until it is changed.

## Rules for every call

| | |
|---|---|
| Address | `https://elmistr.158.101.238.166.sslip.io` (dev). There is no production address yet. |
| Body | JSON, except the file upload |
| `Authorization` | `Bearer <accessToken>` on every call that is not public |
| `Accept-Language` | `ar` or `en`. Changes `message`, and the names of grades and subjects |
| Dates | `2028-09-16`. Lesson times are Egypt time, and other times are UTC |
| Ids | UUIDs, sent as text. Treat them as unknown text: do not count with them or read a time from them |
| Phone numbers | `01012345678` or with the country code. Answers have the country code |
| One-time codes | By WhatsApp, SMS or email, as an admin has set it. Only codes to log in or reset a password can go by email. A server with `OTP_FIXED_CODE=000000` (development only) sends nothing, and every code is `000000`. A code must still be asked for first, at most once a minute. Admins cannot use it |

**Base response.** Every answer has the same five fields, except a file download.

| Field | When it worked | When it failed |
|---|---|---|
| `success` | `true` | `false` |
| `code` | `null` | which error it is; decide with this, never with the text |
| `message` | `null`, or a text to show | a text to show, in the language of the call |
| `data` | what was asked for, or `null` | `null` |
| `errors` | `{}` | for `VALIDATION_FAILED`, the problem with each field |

An error:

```json
{
  "success": false,
  "code": "SLOT_TAKEN",
  "message": "Prep 3 B already has a lesson at this time. Each group needs its own slot",
  "data": null,
  "errors": {}
}
```

An error in the fields:

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are not valid",
  "data": null,
  "errors": {
    "acceptTerms": "must be accepted to create an account",
    "firstName": "is required",
    "password": "must be at least 8 characters with a number, and not too long"
  }
}
```

**Signing in.** The access token lasts 15 minutes and the refresh token 30 days. When a call answers 401, the app [renews the tokens](#refresh) once and sends the call again. When the renewal is refused, the app signs out. When it cannot reach the server, the app stays signed in.

<a id="any-error"></a>

**Errors any call can give**, which the endpoints below do not repeat:

| Status | Code | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | a field is missing or not valid |
| 400 | `MALFORMED_REQUEST`, `INVALID_PARAMETER` | the body or a parameter cannot be read |
| 401 | `AUTHENTICATION_REQUIRED`, `INVALID_ACCESS_TOKEN` | no token, or an old one |
| 403 | `ACCESS_DENIED` | the account does not have the permission |
| 500 | `INTERNAL_ERROR` | a fault in the server |

A teacher has every permission named below by default, also before approval. An admin can change that.

## Screens

### Starting and signing up

#### Start of the app

| When | Calls |
|---|---|
| The phone was signed in before | [`GET /api/me`](#me) |
| After signing in, on every start: the shared data | [`GET /api/grades/options`](#grades)<br>[`GET /api/subjects/options`](#subjects)<br>[`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

The file is read for the photo only, and a season with its groups once for each one that is `OPEN`. The screens below that say "shared data" show these answers and send nothing when they open.

#### Welcome (1.1)

No calls.

#### Create account (1.2)

| When | Calls |
|---|---|
| Opens | [`GET /api/subjects/options`](#subjects) |
| Send code, with `purpose` `SIGN_UP` | [`POST /api/auth/codes`](#send-code) |

Offer only subjects with `active` true.

#### Confirm number (1.4)

| When | Calls |
|---|---|
| The code is complete | [`POST /api/auth/register/teacher`](#register) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/auth/codes`](#send-code) |

Signed in after this, with `status` `PENDING_APPROVAL`.

#### Photo and ID (1.5, 1.6)

| When | Calls |
|---|---|
| Opens | Shared data |
| Take or choose a file | [`POST /api/me/teacher/files`](#upload) |
| Remove a certificate | [`DELETE /api/me/teacher/files/{id}`](#file-delete) |
| Send for review | [`POST /api/me/teacher/review`](#review)<br>[`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file) |

Shown while `status` is `PENDING_APPROVAL` and `reviewRequestedAt` is null. When `rejectionReason` is there, it shows at the top.

#### Account under review (1.7)

| When | Calls |
|---|---|
| Pull down | [`GET /api/me`](#me) |

Shown while `reviewRequestedAt` is set. The teacher may open the app and prepare seasons, but cannot add new students yet.

### Logging in

#### Log in (2.1)

| When | Calls |
|---|---|
| Log in | [`POST /api/auth/login/mobile`](#login) |
| Log in with a code, with `purpose` `LOGIN` | [`POST /api/auth/codes`](#send-code) |

#### Log in with a code (2.2)

| When | Calls |
|---|---|
| The code is complete | [`POST /api/auth/login-with-code`](#login-code) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/auth/codes`](#send-code) |

#### Forgot password (2.3)

| When | Calls |
|---|---|
| Send code | [`POST /api/auth/forgot-password`](#forgot) |

#### Reset code (2.4)

| When | Calls |
|---|---|
| The code is complete | [`POST /api/auth/verify-reset-code`](#verify) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/auth/forgot-password`](#forgot) |

#### New password (2.5, 2.6)

| When | Calls |
|---|---|
| Save password | [`POST /api/auth/reset-password`](#reset) |

Then they log in again: every sign-in has ended.

### Home

#### Today (9.1)

| When | Calls |
|---|---|
| Opens | Shared data |
| Pull down | [`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season)<br>[`GET /api/me`](#me) |

The app as built works out the lessons on the phone from the `slots` of the groups in open seasons. `GET /api/me/teacher/sessions/today` now has them, with the ones of centers and whether each was started. The unpaid amount is `notPaid` in the totals of [Earnings](#t-totals).

#### Inside a session (8.2 to 8.9)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/sessions/today`](#sess-today)<br>[`GET /api/me/teacher/sessions/{id}`](#sess) |
| Start | [`POST /api/me/teacher/groups/{id}/sessions`](#sess-start) |
| Save attendance (8.3) | [`PUT /api/me/teacher/sessions/{id}/attendance`](#attendance-save) |
| Save quiz marks (8.4) | [`PUT /api/me/teacher/sessions/{id}/quiz`](#quiz-save) |
| Save behavior (8.5) | [`PUT /api/me/teacher/sessions/{id}/behavior`](#behavior-save) |
| End session (8.2) | [`POST /api/me/teacher/sessions/{id}/end`](#sess-end) |
| Finish and send reports (8.7). End the session first if it is still running | [`POST /api/me/teacher/sessions/{id}/end`](#sess-end)<br>[`PUT /api/me/teacher/sessions/{id}/report`](#report-save) |
| Correct something (8.8, 8.9): the same calls again | [`PUT /api/me/teacher/sessions/{id}/attendance`](#attendance-save)<br>[`PUT /api/me/teacher/sessions/{id}/quiz`](#quiz-save)<br>[`PUT /api/me/teacher/sessions/{id}/behavior`](#behavior-save)<br>[`PUT /api/me/teacher/sessions/{id}/report`](#report-save) |
| Started by mistake | [`DELETE /api/me/teacher/sessions/{id}`](#sess-cancel) |

Not built in the app yet, so when it calls what is a suggestion. Work out what is done from the answer: attendance when no student has a null `attendance`, quiz when `quizAverage` is there, and the report when `reportSentAt` is there. For payment (8.6), a student with a booking has payments for several sessions: see [Payments of a student](#t-payments). Moving or cancelling a planned session has none either: `DELETE` is only for one started by mistake.

#### Requests (3.2, 3.5, 3.13 to 3.15)

| When | Calls |
|---|---|
| Opens, or scrolls: new ones with `status` `WAITING`, or all of them | [`GET /api/me/teacher/bookings`](#t-bookings) |
| Opens one | [`GET /api/me/teacher/bookings/{id}`](#t-booking) |

Not built in the app yet, which still says "Not available yet", so when it calls what is a suggestion. A request closes by itself at `answerBy` (`NOT_ANSWERED`): nothing is sent, so ask again when the screen opens. After `answerBy` an offer closes in the same way. `NOT_PAID` means that the teacher freed the seat before the first payment.

#### My week (9.2)

Shared data, no calls of its own.

### Groups and students

#### Groups (6.1)

| When | Calls |
|---|---|
| Opens | Shared data |
| Pull down | [`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

#### All students (6.2)

| When | Calls |
|---|---|
| Opens, types a name, or scrolls: `size` 50 | [`GET /api/me/teacher/seasons/{id}/students`](#students) |

#### Group (6.3, 6.4, 8.1, 14.2, 14.3)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |
| Shows its sessions, or scrolls: with `groupId` | [`GET /api/me/teacher/sessions`](#sess-list) |
| Opens a session | [`GET /api/me/teacher/sessions/{id}`](#sess) |

Read only when its season is `SAVED`. `progress` has the attendance of the group and `studentProgress` that of each student. The app works out the planned sessions from the `slots`. The list of sessions is not built in the app yet. The unpaid amount is `notPaid` in the totals of [Earnings](#t-totals).

#### Student in a group (6.7)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |
| Changes how they pay, or paid in cash | [`PATCH /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-save) |
| Remove | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Payments, not built in the app yet: with `studentId` | [`GET /api/me/teacher/payments`](#t-payments) |
| Keep payments for a student without a booking, not built in the app yet | [`POST /api/me/teacher/groups/{groupId}/students/{kind}/{studentId}/booking`](#t-assign) |
| Sessions, marks and behavior, not built in the app yet | [`GET /api/me/teacher/students/{studentId}/attendance`](#student-attendance) |

#### Move a student (7.1, 7.2)

| When | Calls |
|---|---|
| Opens | Shared data |
| Move: reads who is in the new group, then saves them with the student added | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Undo, back to the group before | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save) |
| Undo, for one who had no group | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove) |

Saving a group replaces everyone in it, so always read it first.

#### New student (6.5, 6.6, 12.14 to 12.16)

| When | Calls |
|---|---|
| Add student | [`POST /api/me/teacher/groups/{id}/students`](#student-new)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

### Seasons

#### Seasons (12.1, 12.18)

Shared data, no calls of its own.

#### Season (12.4, 12.9, 12.17, 14.1)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/seasons/{id}`](#season)<br>[`GET /api/me/teacher/seasons/{id}/slots`](#slots) |

The steps: slots when there are none, groups when there are none, and then the groups. `progress` has the number of sessions and the attendance (14.1). A season with a `center` has no slots to list, and only the center can change it.

#### Saved session (14.4)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/sessions/{id}`](#sess) |

Not built in the app yet.

#### New season, or change the dates (12.2, 12.3)

| When | Calls |
|---|---|
| Create season | [`POST /api/me/teacher/seasons`](#season-new)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Save changes | [`PATCH /api/me/teacher/seasons/{id}`](#season-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Delete this season | [`DELETE /api/me/teacher/seasons/{id}`](#season-delete)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

#### Slots (5.4, 12.5 to 12.8)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/seasons/{id}/slots`](#slots) |
| Add slots | [`POST /api/me/teacher/seasons/{id}/slots`](#slots-new) |
| Change a time | [`PUT /api/me/teacher/slots/{id}`](#slot-save) |
| Delete a free slot | [`DELETE /api/me/teacher/slots/{id}`](#slot-delete) |

The second step, after the season and before its groups. Several days with one time are one call with a slot for each day. Turning a slot off for new bookings (5.4) has no endpoint yet.

#### New group, or edit a group (12.10 to 12.12)

| When | Calls |
|---|---|
| Opens: choose one or more slots whose `group` is null | [`GET /api/me/teacher/seasons/{id}/slots`](#slots) |
| Next: students | [`POST /api/me/teacher/seasons/{id}/groups`](#group-new)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Save changes | [`PATCH /api/me/teacher/groups/{id}`](#group-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Delete group | [`DELETE /api/me/teacher/groups/{id}`](#group-delete)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

The app sends every field when it saves, not only what changed.

#### Choose students (12.13, 12.16)

| When | Calls |
|---|---|
| Opens: the group, and every page of the students of its grade, `size` 100 | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`GET /api/me/teacher/seasons/{id}/students`](#students) |
| Save group | [`PUT /api/me/teacher/groups/{id}/students`](#students-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

#### Copy groups (13.1, 13.2, 13.4)

| When | Calls |
|---|---|
| Opens: the old season | [`GET /api/me/teacher/seasons/{id}`](#season) |
| Copy: first the times of all the groups, then each group with its new slots | [`POST /api/me/teacher/seasons/{id}/slots`](#slots-new)<br>[`POST /api/me/teacher/seasons/{id}/groups`](#group-new) |
| Copy with the same students, for each group | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`GET /api/me/teacher/seasons/{id}/students`](#students)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save) |
| After the last one | [`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

There is no single call for this. One group that fails does not stop the others.

### Profile

#### My profile (4.1)

| When | Calls |
|---|---|
| Opens | Shared data |
| Pull down | [`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file) |
| Taking new students, or Save changes | [`PATCH /api/me/teacher/profile`](#profile-save) |

#### Grades you teach (4.2)

| When | Calls |
|---|---|
| Save | [`PATCH /api/me/teacher/profile`](#profile-save)<br>[`GET /api/me/teacher/places-and-prices`](#places) |

Removing a grade deletes its prices, so they are read again.

#### Profile photo (4.3)

| When | Calls |
|---|---|
| Take or choose a photo, with `kind` `PHOTO` | [`POST /api/me/teacher/files`](#upload) |

#### Subjects (4.4)

| When | Calls |
|---|---|
| Save | [`PUT /api/me/subjects`](#subjects-save)<br>[`GET /api/me/teacher/profile`](#profile) |

#### ID and certificates (4.5)

| When | Calls |
|---|---|
| Opens | Shared data |
| Add a file | [`POST /api/me/teacher/files`](#upload) |
| Remove a certificate | [`DELETE /api/me/teacher/files/{id}`](#file-delete) |

#### Places and prices (5.1 to 5.3)

| When | Calls |
|---|---|
| Opens | Shared data |
| Finds a center: `size` 50 | [`GET /api/centers/options`](#centers) |
| Save changes | [`PUT /api/me/teacher/places-and-prices`](#places-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

The request replaces everything: a place or price left out is deleted, and so is a location. Parents find the teacher at a home only when it has `lat` and `lng`: for "Up to 5 km from you" that is where the teacher sets out from. They see it only roughly. The app sends all four prices of a grade and place, or none.

#### Weekly times (5.4)

Shared data, no calls of its own.

As built. In the design this is now the slots of the season.

### Account

#### Account (11.1)

| When | Calls |
|---|---|
| Log out | [`POST /api/auth/logout`](#logout) |

The phone forgets the tokens even when this call fails.

#### Your name (11.1)

| When | Calls |
|---|---|
| Save | [`PATCH /api/me`](#me-save) |

#### Change your mobile number (11.1)

| When | Calls |
|---|---|
| Send code | [`POST /api/me/phone/code`](#phone-code) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/me/phone/code`](#phone-code) |
| The code is complete | [`PUT /api/me/phone`](#phone) |

#### Change password (11.2, 11.3)

| When | Calls |
|---|---|
| Save password | [`PUT /api/me/password`](#password) |

#### Logged-in devices (11.4)

| When | Calls |
|---|---|
| Opens, or pull down | [`GET /api/me/devices`](#devices) |
| Log out a device | [`DELETE /api/me/devices/{id}`](#device-out)<br>[`GET /api/me/devices`](#devices) |

#### Language (11.5)

| When | Calls |
|---|---|
| Choose a language: the names again, with the new `Accept-Language` | [`GET /api/grades/options`](#grades)<br>[`GET /api/subjects/options`](#subjects) |

#### Help (11.6)

No calls.

### My plan

#### My plan (15.1, 15.9, 15.14, 15.15, 15.18 to 15.20)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/plan`](#plan) |
| The payments under it | [`GET /api/me/teacher/plan/payments`](#plan-payments) |

Hide everything about plans while `limitsOn` is false: nothing is refused then. `ended` is only there during the 7 days to renew (15.15). After them a group is `OPEN`, `FINISHING` until its `paidUntil` (15.18) or `READ_ONLY` (15.19). Nobody gets a message 7 days before the end (15.14): work that out from `endDate`. When `renews` is true, `endDate` is the day that it renews (15.20). "Cancel or change the card" opens the subscriptions in the store of `store`: the backend cannot cancel it. After a plan ended, an admin can also renew it for cash. Among the payments, `store` and `orderId` are null for cash.

#### Choose a plan (3.11, 15.2 to 15.4, 15.11, 15.12)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/plan`](#plan)<br>[`GET /api/me/teacher/plans`](#plans) |

Also shown after `PLAN_FULL`. `monthlyDue` and `seasonDue` are what is left to pay: only the difference to a `bigger` plan for the same period. Offer the current plan for renewing, and no smaller one. `monthProduct` and `seasonProduct` are what to buy in the store. Null means that it cannot be bought now: for a season, the teacher has no season to pay for, or a month still renews and has to be cancelled in the store first. Show the price that the store gives for the product.

#### Choose the groups to keep (15.16, 15.17)

| When | Calls |
|---|---|
| Opens, when `canChooseGroups` is true | [`GET /api/me/teacher/plan`](#plan) |
| Keep these groups | [`PUT /api/me/teacher/plan/groups`](#plan-keep) |

The students of the chosen groups together cannot be more than `plan.maxStudents`, and one in two groups counts once. During the 7 days the choice can be changed, and only counts after them. When `mustChooseGroups` is true the days are over: the choice counts at once and cannot be changed, so ask first. The other groups finish their paid sessions. A bigger plan opens all groups again.

### Requests and earnings

#### Answer a request (3.3, 3.4, 3.6 to 3.12)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/bookings/{id}`](#t-booking) |
| Accept (3.4) | [`POST /api/me/teacher/bookings/{id}/accept`](#t-accept) |
| The parent asked for free times (3.8): first make a group with exactly the `slots` and the `place` of the request, then accept with its id | [`POST /api/me/teacher/seasons/{id}/groups`](#group-new)<br>[`POST /api/me/teacher/bookings/{id}/accept`](#t-accept) |
| Offer another group (3.9, 3.10) | [`POST /api/me/teacher/bookings/{id}/offer`](#t-offer) |
| Decline (3.6, 3.7) | [`POST /api/me/teacher/bookings/{id}/decline`](#t-decline) |

Not built in the app yet. `group` is null when the parent asked for free times. `parent` and `student` are the same person for an adult (3.12). After `PLAN_FULL` (3.11) the request keeps waiting: show Choose a plan. Accepting and declining have no undo, so ask first.

#### Earnings (7.6, 7.7, 10.1 to 10.3)

| When | Calls |
|---|---|
| Opens, with the first and last day of the month in `from` and `to` | [`GET /api/me/teacher/payments/totals`](#t-totals) |
| Received: with `status` `PAID` | [`GET /api/me/teacher/payments`](#t-payments) |
| Not paid: with `status` `DUE` or `LATE` | [`GET /api/me/teacher/payments`](#t-payments) |
| Refunds | [`GET /api/me/teacher/refunds`](#t-refunds) |
| Paid back, in cash or by transfer | [`POST /api/me/teacher/refunds/{id}/refunded`](#t-refunded) |

Not built in the app yet. Money only comes from bookings: a student that the teacher added without one is not counted. In the list, `from` and `to` are the days that payments are due, but in the totals the days that they were paid. A refund is `NOT_RECEIVED` when the parent says that it did not arrive; mark it again after paying. Payments with `method` `ONLINE` are marked by themselves.

#### Payments of a student (7.8, 7.9, 8.6, 10.4 to 10.6)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/bookings/{id}`](#t-booking) |
| The cash arrived | [`POST /api/me/teacher/payments/{id}/paid`](#t-paid) |
| Undo, only for cash | [`DELETE /api/me/teacher/payments/{id}/paid`](#t-undo) |
| Late: give 7 more days | [`POST /api/me/teacher/payments/{id}/more-time`](#t-more-time) |
| Late: free the seat, after `seatKeptUntil` | [`POST /api/me/teacher/payments/{id}/free-seat`](#t-free-seat) |
| End the booking, with a refund | [`POST /api/me/teacher/bookings/{id}/end`](#t-end) |

Not built in the app yet. A term or full year has a payment for every 4 weeks. When the student misses a session of it, `missed` of the next unpaid payment goes up and its `amount` goes down, to `NO_CHARGE` when nothing is left. A session missed in one session or several sessions stays, to be used later. Reminders to parents have no endpoint yet.

#### How parents pay me (16.1 to 16.3)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/ways-to-pay`](#t-ways) |
| Turns cash or online on or off | [`PUT /api/me/teacher/ways-to-pay`](#t-ways-save) |
| Send for checking (16.2) | [`PUT /api/me/teacher/payout-account`](#t-payout) |

Not built in the app yet. `account` is null until one was sent. `CHECKING` is 16.3, and `REJECTED` has a `rejectReason`: send it again. Parents can pay online when `online` is true. After a new account is sent they can only pay in cash until it is checked. The fee of the payment company in the example (16.1) has no endpoint.

#### Online money (16.4)

| When | Calls |
|---|---|
| Opens, or scrolls | [`GET /api/me/teacher/ways-to-pay`](#t-ways)<br>[`GET /api/me/teacher/online-payments`](#t-online) |

Not built in the app yet. It shows what parents paid. The payment company does not tell this backend its fee, or when it sends the money, so "on the way" and "received" cannot be shown yet.

#### Pay for a plan (15.5 to 15.8, 15.10, 15.12, 15.13)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/plan/stores`](#plan-stores) |
| The store says that it is bought or waiting | [`POST /api/me/teacher/plan/purchases`](#plan-buy) |
| Check again (15.6), or restore purchases | [`POST /api/me/teacher/plan/purchases`](#plan-buy) |
| Receipt (15.10) | [`GET /api/me/teacher/plan/payments`](#plan-payments) |

Not built in the app yet. When `stores` does not have the store of the phone, only an admin can give a plan. Give `accountToken` to the store when buying. After buying, send its `token` with the `productId`. `started` is 15.8 or 15.13. `WAITING` is 15.6: the plan starts by itself when the money comes. When the store itself says that it failed, show 15.7 and send nothing. With `needsReview`, it was paid but the plan could not start, and an admin looks at it. For a bigger month on Google Play, start the purchase as a replacement of the old one, and charge the difference at once.

## Endpoints

<a id="code-channels"></a>

### List the channels that can send a code

`GET /api/auth/codes/channels`

Public, no token. The first one is used when no channel is chosen. Offer them for sending a code again. The list is the same for everyone, so it says nothing about an account. `purpose` is `SIGN_UP`, `LOGIN`, `CHANGE_PHONE` or `RESET_PASSWORD`. The first channel is the one used when none is chosen.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `purpose` | query | `SIGN_UP` \| `LOGIN` \| `CHANGE_PHONE` \| `RESET_PASSWORD` | yes |  |

```http
GET /api/auth/codes/channels?purpose=LOGIN
Accept-Language: en
```

#### Response

Status 200: `data` is a list of `WHATSAPP`, `SMS` and `EMAIL`, the first to use first.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    "WHATSAPP",
    "EMAIL"
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="send-code"></a>

### Send a sign-up or login code

`POST /api/auth/codes`

Public, no token. The code lasts 5 minutes and allows five guesses. One a minute and five an hour for each number. An admin decides whether it goes by WhatsApp or SMS. A login code may also go to the email of the account. Without a `channel` the first one that works is used. A chosen `channel` is the only one used. For `LOGIN` the answer is the same whether or not the number has an account.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `phone` | text | yes | up to 30 characters |
| `purpose` | `SIGN_UP` \| `LOGIN` | yes |  |
| `channel` | `WHATSAPP` \| `SMS` \| `EMAIL` | no |  |

```http
POST /api/auth/codes
Accept-Language: en
Content-Type: application/json

{
  "phone": "+201090000001",
  "purpose": "SIGN_UP"
}
```

#### Response

Status 202: `data` is null, and `message` is a text to show, in the language of the call.

```json
{
  "success": true,
  "code": null,
  "message": "We sent a code to your phone. It works for 5 minutes",
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PHONE` | not a phone number | Enter an Egyptian mobile number, or include the country code, such as +201012345678 |
| 400 | `CHANNEL_UNAVAILABLE` | the chosen `channel` cannot send this code now | Codes cannot be sent this way right now. Choose another way |
| 429 | `TOO_MANY_CODES` | one a minute, five an hour | Please wait a minute before asking for another code. You can ask for five an hour |
| 503 | `CODES_UNAVAILABLE` | no channel that can send it is set up | Codes cannot be sent right now, please contact support |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PHONE",
  "message": "Enter an Egyptian mobile number, or include the country code, such as +201012345678",
  "data": null,
  "errors": {}
}
```

<a id="register"></a>

### Create a teacher account

`POST /api/auth/register/teacher`

Public, no token. Needs a `SIGN_UP` code. The teacher is signed in with status `PENDING_APPROVAL` until an admin approves them.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | yes | up to 75 characters |
| `lastName` | text | yes | up to 75 characters |
| `phone` | text | yes | up to 30 characters |
| `code` | text | yes | up to 20 characters |
| `subjects` | list of text | yes | at least one |
| `password` | text | yes | at least 8 characters with a number |
| `acceptTerms` | true or false | yes | must be `true` |
| `deviceName` | text | no | up to 100 characters |

```http
POST /api/auth/register/teacher
Accept-Language: en
Content-Type: application/json

{
  "firstName": "Mariam",
  "lastName": "Adel",
  "phone": "+201090000001",
  "code": "688296",
  "subjects": [
    "MATH"
  ],
  "password": "secret-2027",
  "acceptTerms": true,
  "deviceName": "iPhone 17"
}
```

#### Response

Status 201: `data` is [AuthResponse](#authresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "user": {
      "id": "01a2c88e-24e2-7dd2-935c-7629d1d312b1",
      "firstName": "Mariam",
      "lastName": "Adel",
      "fullName": "Mariam Adel",
      "email": null,
      "emailVerified": false,
      "phone": "+201090000001",
      "phoneVerified": true,
      "hasPassword": true,
      "invited": false,
      "status": "PENDING_APPROVAL",
      "roles": [
        "TEACHER"
      ],
      "permissions": [
        "MY_TEACHING_READ",
        "MY_TEACHING_UPDATE"
      ],
      "relation": null,
      "grade": null,
      "subjects": [
        "MATH"
      ],
      "teachingPlaces": [],
      "managedCenterId": null,
      "reviewRequestedAt": null,
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T20:04:48.481931Z",
      "createdAt": "2026-12-30T20:04:48.482897Z"
    },
    "tokens": {
      "accessToken": "...",
      "refreshToken": "...",
      "expiresInSeconds": 900,
      "tokenType": "Bearer"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_CODE` | wrong, expired, or five wrong guesses | The code is not correct or has expired. Check it, or ask for a new one |
| 400 | `INVALID_PHONE` | not a phone number | Enter an Egyptian mobile number, or include the country code, such as +201012345678 |
| 400 | `INVALID_SUBJECT` | unknown or not active | Choose subjects from the list |
| 409 | `PHONE_IN_USE` | the number has an account | This phone number is already in use |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_CODE",
  "message": "The code is not correct or has expired. Check it, or ask for a new one",
  "data": null,
  "errors": {}
}
```

<a id="login"></a>

### Sign in to the teacher or parent app

`POST /api/auth/login/mobile`

Public, no token. `role` says which app it is: `TEACHER` for the teacher app, `USER` for the parent app. An account without that role is refused with `WRONG_APP`. The user has only what the apps need. `device` is shown in `GET /api/me/devices`. A teacher with status `PENDING_APPROVAL` can sign in. `GET /api/me` has the rest of the account, such as its `permissions`. The teacher app as built still calls `POST /api/auth/login`, which takes a `deviceName` in place of `role` and `device`.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `identifier` | text | yes | up to 254 characters |
| `password` | text | yes | up to 200 characters |
| `role` | `TEACHER` \| `USER` | yes | `TEACHER` in the teacher app, `USER` in the parent app |
| `device` | `DeviceRequest` | yes | the phone, for the list of signed-in devices |

`DeviceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `name` | text | yes | up to 100 characters; such as `Samsung A54` |
| `platform` | `ANDROID` \| `IOS` | yes |  |
| `osVersion` | text | no | up to 50 characters; such as `19.1` |
| `appVersion` | text | no | up to 50 characters; such as `1.4.0` |

```http
POST /api/auth/login/mobile
Accept-Language: en
Content-Type: application/json

{
  "identifier": "teacher1@example.com",
  "password": "secret-2027",
  "role": "TEACHER",
  "device": {
    "name": "iPhone 17",
    "platform": "IOS",
    "osVersion": "19.1",
    "appVersion": "1.4.0"
  }
}
```

#### Response

Status 200: `data` is [MobileAuthResponse](#mobileauthresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "user": {
      "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
      "firstName": "Hala",
      "lastName": "Mostafa",
      "fullName": "Hala Mostafa",
      "email": "teacher1@example.com",
      "phone": "+447700900100",
      "hasPassword": true,
      "status": "ACTIVE",
      "roles": [
        "TEACHER"
      ],
      "relation": null,
      "grade": null,
      "subjects": [
        "MATH",
        "PHYSICS"
      ],
      "teachingPlaces": [
        "CENTER",
        "STUDENT_HOME"
      ],
      "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
      "rejectionReason": null
    },
    "tokens": {
      "accessToken": "...",
      "refreshToken": "...",
      "expiresInSeconds": 900,
      "tokenType": "Bearer"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 401 | `BAD_CREDENTIALS` | no such account, or a wrong password | The email, phone number or password is not correct |
| 403 | `WRONG_APP` | the account does not have this `role` | This account is for another app. Please sign in with the right app |
| 403 | `ACCOUNT_SUSPENDED` | an admin suspended the account | This account is suspended |

For example, status 401:

```json
{
  "success": false,
  "code": "BAD_CREDENTIALS",
  "message": "The email, phone number or password is not correct",
  "data": null,
  "errors": {}
}
```

<a id="login-code"></a>

### Sign in with a code

`POST /api/auth/login-with-code`

Public, no token. Needs a `LOGIN` code. This call does not check which app it is: refuse an account whose `roles` has no `TEACHER`, and log it out again. The answer has the whole account, more than the login with a password.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `phone` | text | yes | up to 30 characters |
| `code` | text | yes | up to 20 characters |
| `deviceName` | text | no | up to 100 characters |

```http
POST /api/auth/login-with-code
Accept-Language: en
Content-Type: application/json

{
  "phone": "+447700900101",
  "code": "743229",
  "deviceName": "iPhone 17"
}
```

#### Response

Status 200: `data` is [AuthResponse](#authresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "user": {
      "id": "01a2c88e-1cc3-7014-a958-f3c0c54bea3a",
      "firstName": "طارق",
      "lastName": "فؤاد",
      "fullName": "طارق فؤاد",
      "email": "teacher2@example.com",
      "emailVerified": false,
      "phone": "+447700900101",
      "phoneVerified": true,
      "hasPassword": true,
      "invited": false,
      "status": "ACTIVE",
      "roles": [
        "TEACHER"
      ],
      "permissions": [
        "MY_TEACHING_READ",
        "MY_TEACHING_UPDATE"
      ],
      "relation": null,
      "grade": null,
      "subjects": [
        "ARABIC",
        "SOCIAL_STUDIES"
      ],
      "teachingPlaces": [
        "TEACHER_HOME"
      ],
      "managedCenterId": null,
      "reviewRequestedAt": "2026-12-30T20:04:46.465799Z",
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T20:04:46.400671Z",
      "createdAt": "2026-12-30T20:04:46.403021Z"
    },
    "tokens": {
      "accessToken": "...",
      "refreshToken": "...",
      "expiresInSeconds": 900,
      "tokenType": "Bearer"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_CODE` | wrong, expired, or no account with this number | The code is not correct or has expired. Check it, or ask for a new one |
| 400 | `INVALID_PHONE` | not a phone number | Enter an Egyptian mobile number, or include the country code, such as +201012345678 |
| 403 | `ACCOUNT_SUSPENDED` | an admin suspended the account | This account is suspended |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_CODE",
  "message": "The code is not correct or has expired. Check it, or ask for a new one",
  "data": null,
  "errors": {}
}
```

<a id="refresh"></a>

### Exchange a refresh token for new tokens

`POST /api/auth/refresh`

Public, no token. Each refresh token works once. When the answer got lost, the same one can be sent again within 30 seconds. Using it later ends all of the user's sessions. Save both new tokens. Send one refresh at a time: using a token twice ends every sign-in of the user.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `refreshToken` | text | yes | up to 200 characters |

```http
POST /api/auth/refresh
Accept-Language: en
Content-Type: application/json

{
  "refreshToken": "..."
}
```

#### Response

Status 200: `data` is [AuthResponse](#authresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "user": {
      "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
      "firstName": "Hala",
      "lastName": "Mostafa",
      "fullName": "Hala Mostafa",
      "email": "teacher1@example.com",
      "emailVerified": false,
      "phone": "+447700900100",
      "phoneVerified": true,
      "hasPassword": true,
      "invited": false,
      "status": "ACTIVE",
      "roles": [
        "TEACHER"
      ],
      "permissions": [
        "MY_TEACHING_READ",
        "MY_TEACHING_UPDATE"
      ],
      "relation": null,
      "grade": null,
      "subjects": [
        "MATH",
        "PHYSICS"
      ],
      "teachingPlaces": [
        "CENTER",
        "STUDENT_HOME"
      ],
      "managedCenterId": null,
      "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
      "createdAt": "2026-12-30T20:04:46.234563Z"
    },
    "tokens": {
      "accessToken": "...",
      "refreshToken": "...",
      "expiresInSeconds": 900,
      "tokenType": "Bearer"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 401 | `INVALID_REFRESH_TOKEN` | used, expired or signed out: show the login screen | Your session has ended, please sign in again |
| 403 | `ACCOUNT_SUSPENDED` | an admin suspended the account | This account is suspended |

For example, status 401:

```json
{
  "success": false,
  "code": "INVALID_REFRESH_TOKEN",
  "message": "Your session has ended, please sign in again",
  "data": null,
  "errors": {}
}
```

<a id="logout"></a>

### Sign out by revoking the refresh token

`POST /api/auth/logout`

Public, no token. An unknown token is not an error.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `refreshToken` | text | yes | up to 200 characters |

```http
POST /api/auth/logout
Accept-Language: en
Content-Type: application/json

{
  "refreshToken": "..."
}
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="forgot"></a>

### Send a password reset code

`POST /api/auth/forgot-password`

Public, no token. It goes to the phone number or the email of the account, as an admin decides. The answer is the same whether or not the account exists. The code lasts 10 minutes. Without a `channel` the first one that works is used. A chosen `channel` is the only one used. At most one is sent per minute and five per hour. Over the limit, the answer is still 202 but nothing is sent.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `identifier` | text | yes | up to 254 characters |
| `channel` | `WHATSAPP` \| `SMS` \| `EMAIL` | no |  |

```http
POST /api/auth/forgot-password
Accept-Language: en
Content-Type: application/json

{
  "identifier": "+201090000001"
}
```

#### Response

Status 202: `data` is null, and `message` is a text to show, in the language of the call.

```json
{
  "success": true,
  "code": null,
  "message": "If this account exists, a code is on its way to its phone number or email. If it does not arrive, wait a minute and try again",
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `CHANNEL_UNAVAILABLE` | the chosen `channel` cannot send this code now | Codes cannot be sent this way right now. Choose another way |
| 503 | `CODES_UNAVAILABLE` | no channel that can send it is set up | Codes cannot be sent right now, please contact support |

For example, status 400:

```json
{
  "success": false,
  "code": "CHANNEL_UNAVAILABLE",
  "message": "Codes cannot be sent this way right now. Choose another way",
  "data": null,
  "errors": {}
}
```

<a id="verify"></a>

### Exchange the code for a reset token

`POST /api/auth/verify-reset-code`

Public, no token. Five wrong guesses cancel the code. Only the latest code works.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `identifier` | text | yes | up to 254 characters |
| `code` | text | yes | up to 20 characters |

```http
POST /api/auth/verify-reset-code
Accept-Language: en
Content-Type: application/json

{
  "identifier": "+201090000001",
  "code": "197442"
}
```

#### Response

Status 200: `data` is [ResetTokenResponse](#resettokenresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "resetToken": "...",
    "expiresInSeconds": 600
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_RESET_CODE` | wrong, expired, or five wrong guesses | The code is not correct or has expired. Check it, or ask for a new one |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_RESET_CODE",
  "message": "The code is not correct or has expired. Check it, or ask for a new one",
  "data": null,
  "errors": {}
}
```

<a id="reset"></a>

### Set a new password with the reset token

`POST /api/auth/reset-password`

Public, no token. The token works once and lasts 10 minutes. All of the user's sessions end.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `resetToken` | text | yes | up to 200 characters |
| `newPassword` | text | yes | at least 8 characters with a number |

```http
POST /api/auth/reset-password
Accept-Language: en
Content-Type: application/json

{
  "resetToken": "...",
  "newPassword": "secret-2027"
}
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_RESET_TOKEN` | used, or older than 10 minutes | This password reset has expired, please start again |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_RESET_TOKEN",
  "message": "This password reset has expired, please start again",
  "data": null,
  "errors": {}
}
```

<a id="subjects"></a>

### List the subjects to choose from

`GET /api/subjects/options`

Public, no token. Needs no token, because teachers choose subjects while signing up. All of them, in order and in the language of the caller. Send `code` wherever a request needs a subject. Offer only those with `active` true.

#### Request

```http
GET /api/subjects/options
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [CatalogOption](#catalogoption).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "code": "MATH",
      "name": "Mathematics",
      "active": true
    },
    {
      "code": "ARABIC",
      "name": "Arabic",
      "active": true
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="grades"></a>

### List the grades to choose from

`GET /api/grades/options`

Any signed-in account. For anyone signed in: all of them, in order and in the language of the caller. Send `code` wherever a request needs a grade. Offer only those with `active` true.

#### Request

```http
GET /api/grades/options
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [CatalogOption](#catalogoption).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "code": "PRIMARY_4",
      "name": "Primary 4",
      "active": true
    },
    {
      "code": "PRIMARY_5",
      "name": "Primary 5",
      "active": true
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="centers"></a>

### Search the centers a teacher can choose

`GET /api/centers/options`

Any signed-in account. `search` matches part of the name or address.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/centers/options?search=nile&size=50
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [CenterOption](#centeroption).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center",
        "address": "12 Tahrir Street, Dokki, Giza",
        "lat": 30.0385,
        "lng": 31.2118,
        "active": true,
        "media": [
          {
            "id": "01a2c88e-1b98-7ef1-8579-a26ffe15c122",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 20738,
            "uploadedAt": "2026-12-30T20:04:46.104631Z"
          },
          {
            "id": "01a2c88e-1be0-7283-8f62-3a0debb36408",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 22217,
            "uploadedAt": "2026-12-30T20:04:46.176056Z"
          }
        ]
      }
    ],
    "page": 0,
    "size": 50,
    "totalItems": 1,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="me"></a>

### Get my account

`GET /api/me`

Any signed-in account.

#### Request

```http
GET /api/me
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
    "firstName": "Hala",
    "lastName": "Mostafa",
    "fullName": "Hala Mostafa",
    "email": "teacher1@example.com",
    "emailVerified": false,
    "phone": "+447700900100",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "TEACHER"
    ],
    "permissions": [
      "MY_TEACHING_READ",
      "MY_TEACHING_UPDATE"
    ],
    "relation": null,
    "grade": null,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
    "createdAt": "2026-12-30T20:04:46.234563Z"
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="me-save"></a>

### Update my details

`PATCH /api/me`

Any signed-in account. Fields left out are not changed, and an empty `email` removes it. `relation` and `grade` are only for users: `grade` is for one who studies, and an empty one removes it. Only admins may send `phone`: everyone else confirms a new number with a code, at `PUT /api/me/phone`. The app sends only the two names.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | no | up to 75 characters |
| `lastName` | text | no | up to 75 characters |
| `email` | text | no | up to 254 characters |
| `phone` | text | no |  |
| `relation` | `MOTHER` \| `FATHER` \| `GUARDIAN` | no |  |
| `grade` | text | no |  |

```http
PATCH /api/me
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "firstName": "Hala",
  "lastName": "Mostafa"
}
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
    "firstName": "Hala",
    "lastName": "Mostafa",
    "fullName": "Hala Mostafa",
    "email": "teacher1@example.com",
    "emailVerified": false,
    "phone": "+447700900100",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "TEACHER"
    ],
    "permissions": [
      "MY_TEACHING_READ",
      "MY_TEACHING_UPDATE"
    ],
    "relation": null,
    "grade": null,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
    "createdAt": "2026-12-30T20:04:46.234563Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 403 | `ACCESS_DENIED` | a teacher sent `phone`, `grade` or `relation` | You do not have permission to do this |

For example, status 403:

```json
{
  "success": false,
  "code": "ACCESS_DENIED",
  "message": "You do not have permission to do this",
  "data": null,
  "errors": {}
}
```

<a id="phone-code"></a>

### Send a code to my new phone number

`POST /api/me/phone/code`

Any signed-in account. The same limits as the other codes. Send a `channel` to choose one, for example to send it again another way.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `phone` | text | yes | up to 30 characters |
| `channel` | `WHATSAPP` \| `SMS` \| `EMAIL` | no |  |

```http
POST /api/me/phone/code
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "phone": "+201090000009"
}
```

#### Response

Status 202: `data` is null, and `message` is a text to show, in the language of the call.

```json
{
  "success": true,
  "code": null,
  "message": "We sent a code to your phone. It works for 5 minutes",
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PHONE` | not a phone number | Enter an Egyptian mobile number, or include the country code, such as +201012345678 |
| 400 | `CHANNEL_UNAVAILABLE` | the chosen `channel` cannot send this code now | Codes cannot be sent this way right now. Choose another way |
| 429 | `TOO_MANY_CODES` | one a minute, five an hour | Please wait a minute before asking for another code. You can ask for five an hour |
| 503 | `CODES_UNAVAILABLE` | no channel that can send it is set up | Codes cannot be sent right now, please contact support |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PHONE",
  "message": "Enter an Egyptian mobile number, or include the country code, such as +201012345678",
  "data": null,
  "errors": {}
}
```

<a id="phone"></a>

### Change my phone number

`PUT /api/me/phone`

Any signed-in account. Needs the code sent to the new number. If a teacher added children to this number before, they move to my account.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `phone` | text | yes | up to 30 characters |
| `code` | text | yes | up to 20 characters |

```http
PUT /api/me/phone
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "phone": "+201090000009",
  "code": "273118"
}
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
    "firstName": "Hala",
    "lastName": "Mostafa",
    "fullName": "Hala Mostafa",
    "email": "teacher1@example.com",
    "emailVerified": false,
    "phone": "+201090000009",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "TEACHER"
    ],
    "permissions": [
      "MY_TEACHING_READ",
      "MY_TEACHING_UPDATE"
    ],
    "relation": null,
    "grade": null,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
    "createdAt": "2026-12-30T20:04:46.234563Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_CODE` | wrong or expired | The code is not correct or has expired. Check it, or ask for a new one |
| 400 | `INVALID_PHONE` | not a phone number | Enter an Egyptian mobile number, or include the country code, such as +201012345678 |
| 409 | `PHONE_IN_USE` | another account has it | This phone number is already in use |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_CODE",
  "message": "The code is not correct or has expired. Check it, or ask for a new one",
  "data": null,
  "errors": {}
}
```

<a id="password"></a>

### Change my password

`PUT /api/me/password`

Any signed-in account. This device stays signed in.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `currentPassword` | text | no | required when `hasPassword` is true |
| `newPassword` | text | yes | at least 8 characters with a number |
| `logOutOtherDevices` | true or false | no | left out means `true` |

```http
PUT /api/me/password
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "currentPassword": "secret-2027",
  "newPassword": "secret-2027",
  "logOutOtherDevices": false
}
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `WRONG_PASSWORD` | `currentPassword` is wrong | The current password is not correct |

For example, status 400:

```json
{
  "success": false,
  "code": "WRONG_PASSWORD",
  "message": "The current password is not correct",
  "data": null,
  "errors": {}
}
```

<a id="devices"></a>

### List my signed-in devices

`GET /api/me/devices`

Any signed-in account. `current` marks this device.

#### Request

```http
GET /api/me/devices
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [DeviceResponse](#deviceresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "0519304d-615a-46dc-a51a-f750e8130d4a",
      "name": "iPhone 17",
      "platform": "IOS",
      "osVersion": "19.1",
      "appVersion": "1.4.0",
      "signedInAt": "2026-12-30T20:04:48.806638Z",
      "lastUsedAt": "2026-12-30T20:04:48.819905Z",
      "current": true
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="device-out"></a>

### Sign out a device

`DELETE /api/me/devices/{id}`

Any signed-in account. It loses access within 15 minutes, when its access token expires.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | text | yes |  |

```http
DELETE /api/me/devices/0a47047b-2c5c-4e1a-8ab5-a09c2aec236d
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `DEVICE_NOT_FOUND` | signed out already | This device is already signed out |

For example, status 404:

```json
{
  "success": false,
  "code": "DEVICE_NOT_FOUND",
  "message": "This device is already signed out",
  "data": null,
  "errors": {}
}
```

<a id="subjects-save"></a>

### Replace the subjects I teach

`PUT /api/me/subjects`

Needs `MY_TEACHING_UPDATE`. Only for teachers.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `subjects` | list of text | yes | at least one |

```http
PUT /api/me/subjects
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "subjects": [
    "MATH",
    "PHYSICS"
  ]
}
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
    "firstName": "Hala",
    "lastName": "Mostafa",
    "fullName": "Hala Mostafa",
    "email": "teacher1@example.com",
    "emailVerified": false,
    "phone": "+447700900100",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "TEACHER"
    ],
    "permissions": [
      "MY_TEACHING_READ",
      "MY_TEACHING_UPDATE"
    ],
    "relation": null,
    "grade": null,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
    "createdAt": "2026-12-30T20:04:46.234563Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_SUBJECT` | unknown or not active | Choose subjects from the list |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_SUBJECT",
  "message": "Choose subjects from the list",
  "data": null,
  "errors": {}
}
```

<a id="profile"></a>

### Get my teacher profile

`GET /api/me/teacher/profile`

Needs `MY_TEACHING_READ`.

#### Request

```http
GET /api/me/teacher/profile
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [TeacherProfileResponse](#teacherprofileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "about": "I explain maths and physics step by step, with a short test every week.",
    "yearsOfExperience": 12,
    "takingNewStudents": true,
    "grades": [
      "PREP_1",
      "PREP_2"
    ],
    "subjects": [
      "MATH",
      "PHYSICS"
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="profile-save"></a>

### Update my teacher profile

`PATCH /api/me/teacher/profile`

Needs `MY_TEACHING_UPDATE`. Fields left out are not changed, and an empty `about` removes it. `grades` replaces the whole list, and the prices of a removed grade are deleted. Subjects are changed with `PUT /api/me/subjects`.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `about` | text | no | up to 1000 characters; an empty text removes it |
| `yearsOfExperience` | number | no | 0 to 70 |
| `takingNewStudents` | true or false | no |  |
| `grades` | list of text | no | at least one; replaces the whole list |

```http
PATCH /api/me/teacher/profile
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "about": "Short homework after every lesson.",
  "yearsOfExperience": 12,
  "takingNewStudents": true,
  "grades": [
    "PREP_1",
    "PREP_2"
  ]
}
```

#### Response

Status 200: `data` is [TeacherProfileResponse](#teacherprofileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "about": "Short homework after every lesson.",
    "yearsOfExperience": 12,
    "takingNewStudents": true,
    "grades": [
      "PREP_1",
      "PREP_2"
    ],
    "subjects": [
      "MATH",
      "PHYSICS"
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_GRADE` | unknown or not active | Choose a grade from the list |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_GRADE",
  "message": "Choose a grade from the list",
  "data": null,
  "errors": {}
}
```

<a id="places"></a>

### Get where I teach and my prices

`GET /api/me/teacher/places-and-prices`

Needs `MY_TEACHING_READ`.

#### Request

```http
GET /api/me/teacher/places-and-prices
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [PlacesAndPricesResponse](#placesandpricesresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "places": [
      {
        "place": "CENTER",
        "centers": [
          {
            "id": "01a2cb6d-d88d-7ddf-948e-c057aef9fb95",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-d8fd-7851-bb56-9164c7c156b5",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22205,
                "uploadedAt": "2026-12-31T09:28:23.549169Z"
              },
              {
                "id": "01a2cb6d-d91a-72ac-8143-56832f8f14eb",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:23.578006Z"
              }
            ]
          },
          {
            "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-df76-70b4-825a-fe87532e56a1",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:25.205970Z"
              },
              {
                "id": "01a2cb6d-df8e-7a7a-804b-e538c2397c3e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21557,
                "uploadedAt": "2026-12-31T09:28:25.230488Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null,
        "lat": null,
        "lng": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10,
        "lat": 30.0444,
        "lng": 31.2156
      }
    ],
    "prices": [
      {
        "grade": "PREP_1",
        "place": "CENTER",
        "oneSession": 180,
        "severalSessions": 170,
        "term": 160,
        "fullYear": 150
      },
      {
        "grade": "PREP_1",
        "place": "STUDENT_HOME",
        "oneSession": 230,
        "severalSessions": 220,
        "term": 210,
        "fullYear": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="places-save"></a>

### Save where I teach and my prices

`PUT /api/me/teacher/places-and-prices`

Needs `MY_TEACHING_UPDATE`. Send the whole screen: a place or price left out is removed, and so are the prices of a removed place. Prices are whole EGP for one session, one row for each grade and place, only for grades in the teacher profile. Parents find the teacher at a home only when it has `lat` and `lng`. Works while the account is under review.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `places` | list of `PlaceRequest` | yes | at least one |
| `prices` | list of `PriceRequest` | yes |  |

`PlaceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes |  |
| `centerIds` | list of UUID | no | only for `CENTER` |
| `address` | text | no | up to 300 characters; only for `TEACHER_HOME` and `OTHER`; required for `OTHER` |
| `maxDistanceKm` | number | no | 1 to 100; only for `STUDENT_HOME` |
| `lat` | number | no | -90 to 90; only for `TEACHER_HOME`, and for `STUDENT_HOME`, where the teacher sets out from; send both or neither |
| `lng` | number | no | -180 to 180; as `lat` |

`PriceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `grade` | text | yes |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes |  |
| `oneSession` | number | yes | 1 to 100000, whole EGP |
| `severalSessions` | number | yes | 1 to 100000, whole EGP |
| `term` | number | yes | 1 to 100000, whole EGP |
| `fullYear` | number | yes | 1 to 100000, whole EGP |

```http
PUT /api/me/teacher/places-and-prices
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "places": [
    {
      "place": "CENTER",
      "centerIds": [
        "01a2cb6d-d88d-7ddf-948e-c057aef9fb95",
        "01a2cb6d-df5f-7322-8c2e-dc636627e78d"
      ]
    },
    {
      "place": "STUDENT_HOME",
      "maxDistanceKm": 10,
      "lat": 30.0444,
      "lng": 31.2156
    }
  ],
  "prices": [
    {
      "grade": "PREP_1",
      "place": "CENTER",
      "oneSession": 180,
      "severalSessions": 170,
      "term": 160,
      "fullYear": 150
    },
    {
      "grade": "PREP_1",
      "place": "STUDENT_HOME",
      "oneSession": 230,
      "severalSessions": 220,
      "term": 210,
      "fullYear": 200
    }
  ]
}
```

#### Response

Status 200: `data` is [PlacesAndPricesResponse](#placesandpricesresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "places": [
      {
        "place": "CENTER",
        "centers": [
          {
            "id": "01a2cb6d-d88d-7ddf-948e-c057aef9fb95",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-d8fd-7851-bb56-9164c7c156b5",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22205,
                "uploadedAt": "2026-12-31T09:28:23.549169Z"
              },
              {
                "id": "01a2cb6d-d91a-72ac-8143-56832f8f14eb",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:23.578006Z"
              }
            ]
          },
          {
            "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-df76-70b4-825a-fe87532e56a1",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:25.205970Z"
              },
              {
                "id": "01a2cb6d-df8e-7a7a-804b-e538c2397c3e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21557,
                "uploadedAt": "2026-12-31T09:28:25.230488Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null,
        "lat": null,
        "lng": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10,
        "lat": 30.0444,
        "lng": 31.2156
      }
    ],
    "prices": [
      {
        "grade": "PREP_1",
        "place": "CENTER",
        "oneSession": 180,
        "severalSessions": 170,
        "term": 160,
        "fullYear": 150
      },
      {
        "grade": "PREP_1",
        "place": "STUDENT_HOME",
        "oneSession": 230,
        "severalSessions": 220,
        "term": 210,
        "fullYear": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `PLACE_NOT_DESCRIBED` | `OTHER` without `address` | Describe the other place where you teach |
| 400 | `INVALID_LOCATION` | only one of `lat` and `lng` | Send both the latitude and the longitude |
| 400 | `PRICE_WITHOUT_PLACE` | a price for a place that is not sent | Add the place before setting prices for it |
| 400 | `PRICE_WITHOUT_GRADE` | a price for a grade not in the profile | Add the grade to your profile before setting prices for it |
| 400 | `DUPLICATE_PLACE` | a place sent twice | Each kind of place can be added once |
| 400 | `DUPLICATE_PRICE` | a grade and place sent twice | Each grade can have one set of prices at each place |
| 400 | `INVALID_CENTER` | unknown or not active | Choose centers from the list |

For example, status 400:

```json
{
  "success": false,
  "code": "PLACE_NOT_DESCRIBED",
  "message": "Describe the other place where you teach",
  "data": null,
  "errors": {}
}
```

<a id="files"></a>

### List my photo, ID and certificates

`GET /api/me/teacher/files`

Needs `MY_DOCUMENTS_READ`.

#### Request

```http
GET /api/me/teacher/files
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [TeacherFileResponse](#teacherfileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-2519-7662-98e2-739f95ba39ea",
      "kind": "PHOTO",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T20:04:48.537354Z",
      "checkedAt": null
    },
    {
      "id": "01a2c88e-2520-7824-a9af-c8fdd59c5049",
      "kind": "ID_FRONT",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T20:04:48.544477Z",
      "checkedAt": null
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="file"></a>

### Download one of my files

`GET /api/me/teacher/files/{id}`

Needs `MY_DOCUMENTS_READ`. The only answer that is not the base response: the bytes of the file, with its `Content-Type`. An error is still the base response.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/files/01a2c88e-2519-7662-98e2-739f95ba39ea
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: the bytes of the file.

```http
HTTP/1.1 200
Content-Type: image/jpeg

(the bytes)
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `FILE_NOT_FOUND` | no such file of this teacher | File not found |

For example, status 404:

```json
{
  "success": false,
  "code": "FILE_NOT_FOUND",
  "message": "File not found",
  "data": null,
  "errors": {}
}
```

<a id="upload"></a>

### Upload my photo, a side of my ID or a certificate

`POST /api/me/teacher/files`

Needs `MY_DOCUMENTS_UPDATE`. JPEG or PNG up to 10 MB; a certificate can also be a PDF. A new photo or ID replaces the old one, and up to five certificates are kept. After approval a checked ID cannot change, and new certificates wait for an admin to check them. Changing the ID or certificates during a review means sending it again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `kind` | query | `PHOTO` \| `ID_FRONT` \| `ID_BACK` \| `CERTIFICATE` | yes |  |

Body: `multipart/form-data` with one part, `file`.

```http
POST /api/me/teacher/files?kind=PHOTO
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: multipart/form-data; boundary=XX

--XX
Content-Disposition: form-data; name="file"; filename="me.jpg"
Content-Type: image/jpeg

(the bytes)
--XX--
```

#### Response

Status 201: `data` is [TeacherFileResponse](#teacherfileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-2519-7662-98e2-739f95ba39ea",
    "kind": "PHOTO",
    "contentType": "image/jpeg",
    "sizeBytes": 663,
    "uploadedAt": "2026-12-30T20:04:48.537354Z",
    "checkedAt": null
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_FILE` | not a readable JPEG or PNG, or a PDF that is not a certificate | Use a JPEG or PNG image. A certificate can also be a PDF |
| 413 | `FILE_TOO_LARGE` | over 10 MB | The file is too large. Images and documents can be up to 10 MB, and videos up to 50 MB |
| 409 | `TOO_MANY_CERTIFICATES` | there are five | You can add up to five certificates. Remove one first |
| 409 | `ALREADY_APPROVED` | a checked ID after approval | Your account is already approved, please contact support to change your documents |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_FILE",
  "message": "Use a JPEG or PNG image. A certificate can also be a PDF",
  "data": null,
  "errors": {}
}
```

<a id="file-delete"></a>

### Remove a certificate

`DELETE /api/me/teacher/files/{id}`

Needs `MY_DOCUMENTS_UPDATE`. The photo and ID can only be replaced.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/files/01a2c88e-2526-7ce1-a950-b0ff4c579691
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `FILE_NOT_FOUND` | no such certificate; also for the photo and ID | File not found |

For example, status 404:

```json
{
  "success": false,
  "code": "FILE_NOT_FOUND",
  "message": "File not found",
  "data": null,
  "errors": {}
}
```

<a id="review"></a>

### Send my account for review

`POST /api/me/teacher/review`

Needs `MY_DOCUMENTS_UPDATE`. Needs a photo and both sides of the ID; a certificate is optional. Sets `reviewRequestedAt` on the account. `places` replaces the places of the teacher. A place that stays keeps its details and prices.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `places` | list of `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes | at least one |

```http
POST /api/me/teacher/review
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "places": [
    "CENTER",
    "STUDENT_HOME"
  ]
}
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-24e2-7dd2-935c-7629d1d312b1",
    "firstName": "Mariam",
    "lastName": "Adel",
    "fullName": "Mariam Adel",
    "email": null,
    "emailVerified": false,
    "phone": "+201090000001",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "PENDING_APPROVAL",
    "roles": [
      "TEACHER"
    ],
    "permissions": [
      "MY_TEACHING_READ",
      "MY_TEACHING_UPDATE"
    ],
    "relation": null,
    "grade": null,
    "subjects": [
      "MATH"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:48.575631Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:48.481931Z",
    "createdAt": "2026-12-30T20:04:48.482897Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `PHOTO_AND_ID_REQUIRED` | the photo or a side of the ID is missing | Add your photo and both sides of your ID first |
| 409 | `ALREADY_APPROVED` | the account is active | Your account is already approved, please contact support to change your documents |

For example, status 400:

```json
{
  "success": false,
  "code": "PHOTO_AND_ID_REQUIRED",
  "message": "Add your photo and both sides of your ID first",
  "data": null,
  "errors": {}
}
```

<a id="seasons"></a>

### List my seasons

`GET /api/me/teacher/seasons`

Needs `MY_SEASONS_READ`. The latest first, also those of centers where I teach a group.

#### Request

```http
GET /api/me/teacher/seasons
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [SeasonResponse](#seasonresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "center": null,
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    {
      "id": "01a2c88e-2267-7b12-b842-056f36b97cc5",
      "center": null,
      "startDate": "2025-09-30",
      "endDate": "2026-06-30",
      "status": "SAVED",
      "groupCount": 1,
      "studentCount": 1
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="season-new"></a>

### Create a season

`POST /api/me/teacher/seasons`

Needs `MY_SEASONS_UPDATE`. Its dates cannot overlap another season of my own.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `startDate` | date `2028-09-16` | yes |  |
| `endDate` | date `2028-09-16` | yes |  |

```http
POST /api/me/teacher/seasons
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "startDate": "2028-09-16",
  "endDate": "2029-06-30"
}
```

#### Response

Status 201: `data` is [SeasonResponse](#seasonresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-271c-7574-9310-346a3bc9e638",
    "center": null,
    "startDate": "2028-09-16",
    "endDate": "2029-06-30",
    "status": "OPEN",
    "groupCount": 0,
    "studentCount": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_SEASON_DATES` | the end is not after the start | The end date must be after the start date |
| 400 | `SEASON_IN_PAST` | it has ended already | The end date has already passed. Choose a later one |
| 409 | `SEASON_OVERLAP` | another season has some of these days | You already have a season on some of these dates |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_SEASON_DATES",
  "message": "The end date must be after the start date",
  "data": null,
  "errors": {}
}
```

<a id="season"></a>

### Get a season with its groups

`GET /api/me/teacher/seasons/{id}`

Needs `MY_SEASONS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [SeasonDetailsResponse](#seasondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "season": {
      "id": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "center": null,
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    "groups": [
      {
        "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
        "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "teacher": {
          "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
          "fullName": "Hala Mostafa"
        },
        "name": "Prep 3 A",
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "seats": 12,
        "studentCount": 3,
        "slots": [
          {
            "id": "01a2c88e-2231-773b-a523-a4c97258ef72",
            "day": "SATURDAY",
            "date": null,
            "startTime": "17:00",
            "minutes": 90
          },
          {
            "id": "01a2c88e-2231-7b2b-8518-cc12d54b126f",
            "day": "TUESDAY",
            "date": null,
            "startTime": "17:00",
            "minutes": 90
          }
        ],
        "price": {
          "grade": "PREP_3",
          "place": "CENTER",
          "oneSession": 220,
          "severalSessions": 210,
          "term": 200,
          "fullYear": 190
        }
      },
      {
        "id": "01a2c88e-225b-7445-80af-0212bf968af7",
        "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "teacher": {
          "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
          "fullName": "Hala Mostafa"
        },
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-20c2-77a1-931a-2d7d13e014d5",
          "name": "سنتر النور"
        },
        "seats": 10,
        "studentCount": 1,
        "slots": [
          {
            "id": "01a2c88e-2259-744d-b3af-19354caa6350",
            "day": "SUNDAY",
            "date": null,
            "startTime": "16:00",
            "minutes": 90
          },
          {
            "id": "01a2c88e-2259-7526-b439-71a96046f579",
            "day": "MONDAY",
            "date": "2027-01-04",
            "startTime": "16:00",
            "minutes": 90
          }
        ],
        "price": {
          "grade": "PREP_2",
          "place": "CENTER",
          "oneSession": 200,
          "severalSessions": 190,
          "term": 180,
          "fullYear": 170
        }
      }
    ],
    "progress": {
      "sessionCount": 34,
      "attendancePercent": 86
    },
    "groupProgress": [
      {
        "groupId": "01a2c88e-2236-737c-9f0f-c314f020e640",
        "progress": {
          "sessionCount": 4,
          "attendancePercent": 83
        }
      },
      {
        "groupId": "01a2c88e-225b-7445-80af-0212bf968af7",
        "progress": {
          "sessionCount": 2,
          "attendancePercent": 100
        }
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="season-save"></a>

### Change the dates of a season

`PATCH /api/me/teacher/seasons/{id}`

Needs `MY_SEASONS_UPDATE`. Fields left out are not changed.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `startDate` | date `2028-09-16` | no |  |
| `endDate` | date `2028-09-16` | no |  |

```http
PATCH /api/me/teacher/seasons/01a2c88e-271c-7574-9310-346a3bc9e638
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "startDate": "2028-09-16",
  "endDate": "2029-06-15"
}
```

#### Response

Status 200: `data` is [SeasonResponse](#seasonresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-271c-7574-9310-346a3bc9e638",
    "center": null,
    "startDate": "2028-09-16",
    "endDate": "2029-06-15",
    "status": "OPEN",
    "groupCount": 0,
    "studentCount": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 400 | `INVALID_SEASON_DATES` | the end is not after the start | The end date must be after the start date |
| 400 | `SEASON_IN_PAST` | it would have ended | The end date has already passed. Choose a later one |
| 400 | `INVALID_SLOT` | a single lesson would be outside the dates | Choose either a day of the week or a date within the season, and a time that ends before midnight |
| 409 | `SEASON_HAS_SESSIONS` | a session was held before the new first day | You already held a session before this start date. Choose an earlier one |
| 409 | `SLOT_TAKEN` | the new dates meet a season with a group at the same time | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SEASON_OVERLAP` | another season has some of these days | You already have a season on some of these dates |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="season-delete"></a>

### Delete a season without groups

`DELETE /api/me/teacher/seasons/{id}`

Needs `MY_SEASONS_UPDATE`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/seasons/01a2c88e-271c-7574-9310-346a3bc9e638
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 409 | `SEASON_HAS_GROUPS` | delete its groups first | This season has groups, so it cannot be deleted. Delete them first |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="students"></a>

### List my students with their group in a season

`GET /api/me/teacher/seasons/{id}/students`

Needs `MY_SEASONS_READ` and `MY_STUDENTS_READ`. To choose who goes in a group, send its `grade`: students who have not said what they study are included. `inGroup` is true for only those in a group, and false for only those in none. `search` matches part of the name. In order of name.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `search` | query | text | no |  |
| `grade` | query | text | no |  |
| `inGroup` | query | true or false | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/students?grade=PREP_3&page=0&size=50
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [SeasonStudentResponse](#seasonstudentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3",
        "group": {
          "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
          "name": "Prep 3 A"
        }
      },
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "grade": "PREP_3",
        "group": {
          "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
          "name": "Prep 3 Intensive"
        }
      }
    ],
    "page": 0,
    "size": 50,
    "totalItems": 4,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="slots"></a>

### List the slots of a season

`GET /api/me/teacher/seasons/{id}/slots`

Needs `MY_SEASONS_READ`. From Saturday. `group` is null while a slot is free. Only for a season of my own.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/slots
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [SeasonSlotResponse](#seasonslotresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-22b2-7f02-9fcd-8a9e9340ef38",
      "day": "SATURDAY",
      "date": null,
      "startTime": "10:00",
      "minutes": 90,
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      }
    },
    {
      "id": "01a2c88e-22b2-7f3f-a5c3-a6ef26534e36",
      "day": "SATURDAY",
      "date": null,
      "startTime": "13:00",
      "minutes": 90,
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      }
    }
  ],
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="slots-new"></a>

### Add slots to a season

`POST /api/me/teacher/seasons/{id}/slots`

Needs `MY_SEASONS_UPDATE`. The times when I can teach. They are free until a group takes them. All are added, or none. `SLOT_EXISTS` is for a time that meets another free slot or two in the request, and `SLOT_TAKEN` names the group that already meets then. The answer has only the new slots, from Saturday and not in the order they were sent. Use each `id` in the `slotIds` of a group.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `slots` | list of `SlotRequest` | yes | at least one; at most 50 |

`SlotRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | for every week; send `day` or `date`, not both |
| `date` | date `2028-09-16` | no | for one lesson, inside the season |
| `startTime` | text | yes | `HH:mm`, Egypt time; must end by midnight |
| `minutes` | number | yes | 15 to 480 |

```http
POST /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/slots
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "slots": [
    {
      "day": "THURSDAY",
      "startTime": "06:00",
      "minutes": 60
    },
    {
      "day": "SUNDAY",
      "startTime": "06:00",
      "minutes": 60
    }
  ]
}
```

#### Response

Status 201: `data` is a list of [SeasonSlotResponse](#seasonslotresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-26e9-79a1-b90f-ed9e04607ee2",
      "day": "SUNDAY",
      "date": null,
      "startTime": "06:00",
      "minutes": 60,
      "group": null
    },
    {
      "id": "01a2c88e-26e9-78b8-8518-6ccd52fe580d",
      "day": "THURSDAY",
      "date": null,
      "startTime": "06:00",
      "minutes": 60,
      "group": null
    }
  ],
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 400 | `INVALID_SLOT` | both or neither of `day` and `date`, outside the season, or past midnight | Choose either a day of the week or a date within the season, and a time that ends before midnight |
| 409 | `SLOT_EXISTS` | it meets another free slot, or two in the request meet | There is already a slot at this time |
| 409 | `SLOT_TAKEN` | names the group that already meets then | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="slot-save"></a>

### Change the time of a slot

`PUT /api/me/teacher/slots/{id}`

Needs `MY_SEASONS_UPDATE`. Also moves the group that meets then. Sessions that were held keep their time.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | for every week; send `day` or `date`, not both |
| `date` | date `2028-09-16` | no | for one lesson, inside the season |
| `startTime` | text | yes | `HH:mm`, Egypt time; must end by midnight |
| `minutes` | number | yes | 15 to 480 |

```http
PUT /api/me/teacher/slots/01a2c88e-26e9-78b8-8518-6ccd52fe580d
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "day": "MONDAY",
  "startTime": "06:00",
  "minutes": 60
}
```

#### Response

Status 200: `data` is [SeasonSlotResponse](#seasonslotresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-26e9-78b8-8518-6ccd52fe580d",
    "day": "MONDAY",
    "date": null,
    "startTime": "06:00",
    "minutes": 60,
    "group": null
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SLOT_NOT_FOUND` | no such slot of this teacher | Slot not found in this season |
| 400 | `INVALID_SLOT` | both or neither of `day` and `date`, outside the season, or past midnight | Choose either a day of the week or a date within the season, and a time that ends before midnight |
| 409 | `SLOT_EXISTS` | it meets another free slot, or two in the request meet | There is already a slot at this time |
| 409 | `SLOT_TAKEN` | names the group that already meets then | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SLOT_NOT_FOUND",
  "message": "Slot not found in this season",
  "data": null,
  "errors": {}
}
```

<a id="slot-delete"></a>

### Delete a free slot

`DELETE /api/me/teacher/slots/{id}`

Needs `MY_SEASONS_UPDATE`. One that a group uses must be taken out of the group first.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/slots/01a2c88e-26e9-78b8-8518-6ccd52fe580d
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SLOT_NOT_FOUND` | no such slot of this teacher | Slot not found in this season |
| 409 | `SLOT_IN_GROUP` | names the group that uses it | The group (Group name) meets at this time. Take the slot out of the group first |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SLOT_NOT_FOUND",
  "message": "Slot not found in this season",
  "data": null,
  "errors": {}
}
```

<a id="group-new"></a>

### Add a group to a season

`POST /api/me/teacher/seasons/{id}/groups`

Needs `MY_SEASONS_UPDATE`. Its grade and place must be in the teacher's profile. It takes one or more free slots of the season, which must be added first. `SLOT_TAKEN` names the group that already meets then.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `name` | text | yes | up to 100 characters |
| `grade` | text | yes |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes |  |
| `centerId` | UUID | no | only for `CENTER`; may be left out when the teacher has one center |
| `seats` | number | yes | 1 to 500 |
| `slotIds` | list of UUID | yes | at least one; at most 50; at least one; each is a slot of this season that no other group has |

```http
POST /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/groups
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "name": "Prep 3 B",
  "grade": "PREP_3",
  "place": "CENTER",
  "centerId": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
  "seats": 12,
  "slotIds": [
    "01a2c88e-26e9-79a1-b90f-ed9e04607ee2"
  ]
}
```

#### Response

Status 201: `data` is [GroupResponse](#groupresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-2704-71ef-8079-64c81adac480",
    "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
    "teacher": {
      "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
      "fullName": "Hala Mostafa"
    },
    "name": "Prep 3 B",
    "grade": "PREP_3",
    "place": "CENTER",
    "center": {
      "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
      "name": "Nile Learning Center"
    },
    "seats": 12,
    "studentCount": 0,
    "slots": [
      {
        "id": "01a2c88e-26e9-79a1-b90f-ed9e04607ee2",
        "day": "SUNDAY",
        "date": null,
        "startTime": "06:00",
        "minutes": 60
      }
    ],
    "price": {
      "grade": "PREP_3",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 400 | `GRADE_NOT_TAUGHT` | not in the teacher profile | Add this grade to your profile before creating a group for it |
| 400 | `PLACE_NOT_TAUGHT` | not in places and prices | Add this place to your places and prices before creating a group there |
| 400 | `INVALID_CENTER` | not one of their centers, or none sent and they have several | Choose centers from the list |
| 404 | `SLOT_NOT_FOUND` | one of `slotIds` is not a slot of this season | Slot not found in this season |
| 409 | `SLOT_TAKEN` | another group has one of the slots, or meets at that time in another season | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="group"></a>

### Get a group with its students

`GET /api/me/teacher/groups/{id}`

Needs `MY_SEASONS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/groups/01a2c88e-2236-737c-9f0f-c314f020e640
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [GroupDetailsResponse](#groupdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "group": {
      "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "teacher": {
        "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
        "fullName": "Hala Mostafa"
      },
      "name": "Prep 3 A",
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "seats": 12,
      "studentCount": 3,
      "slots": [
        {
          "id": "01a2c88e-2231-773b-a523-a4c97258ef72",
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
          "id": "01a2c88e-2231-7b2b-8518-cc12d54b126f",
          "day": "TUESDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        }
      ],
      "price": {
        "grade": "PREP_3",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
      }
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3",
        "paysFor": "FULL_YEAR",
        "paidInCash": true,
        "pricePerSession": 190
      },
      {
        "kind": "CHILD",
        "id": "01a2c88e-224d-75be-8060-afe0ac970ade",
        "fullName": "Omar Sayed",
        "grade": "PREP_3",
        "paysFor": "ONE_SESSION",
        "paidInCash": false,
        "pricePerSession": 220
      }
    ],
    "progress": {
      "sessionCount": 4,
      "attendancePercent": 83
    },
    "studentProgress": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
        "attendedCount": 4,
        "sessionCount": 4,
        "quizAverage": 7.0
      },
      {
        "kind": "CHILD",
        "id": "01a2c88e-224d-75be-8060-afe0ac970ade",
        "attendedCount": 4,
        "sessionCount": 4,
        "quizAverage": 7.5
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="group-save"></a>

### Update a group

`PATCH /api/me/teacher/groups/{id}`

Needs `MY_SEASONS_UPDATE`. Fields left out are not changed. When `slotIds` is sent, it replaces all of them, and slots left out are free again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `name` | text | no | up to 100 characters |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `centerId` | UUID | no | only for `CENTER` |
| `seats` | number | no | 1 to 500 |
| `slotIds` | list of UUID | no | at least one; at most 50; the full list; slots left out are free again |

```http
PATCH /api/me/teacher/groups/01a2c88e-2704-71ef-8079-64c81adac480
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "name": "Prep 3 B",
  "grade": "PREP_3",
  "place": "CENTER",
  "centerId": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
  "seats": 10,
  "slotIds": [
    "01a2c88e-26e9-79a1-b90f-ed9e04607ee2"
  ]
}
```

#### Response

Status 200: `data` is [GroupResponse](#groupresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-2704-71ef-8079-64c81adac480",
    "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
    "teacher": {
      "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
      "fullName": "Hala Mostafa"
    },
    "name": "Prep 3 B",
    "grade": "PREP_3",
    "place": "CENTER",
    "center": {
      "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
      "name": "Nile Learning Center"
    },
    "seats": 10,
    "studentCount": 0,
    "slots": [
      {
        "id": "01a2c88e-26e9-79a1-b90f-ed9e04607ee2",
        "day": "SUNDAY",
        "date": null,
        "startTime": "06:00",
        "minutes": 60
      }
    ],
    "price": {
      "grade": "PREP_3",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 400 | `GRADE_NOT_TAUGHT` | not in the teacher profile | Add this grade to your profile before creating a group for it |
| 400 | `PLACE_NOT_TAUGHT` | not in places and prices | Add this place to your places and prices before creating a group there |
| 400 | `INVALID_CENTER` | not one of their centers, or none sent and they have several | Choose centers from the list |
| 404 | `SLOT_NOT_FOUND` | one of `slotIds` is not a slot of this season | Slot not found in this season |
| 409 | `SLOT_TAKEN` | another group has one of the slots, or meets at that time in another season | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `GROUP_FULL` | fewer seats than students | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | a student in it studies in another grade | A group can only have students of its own grade |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="group-delete"></a>

### Delete a group without students

`DELETE /api/me/teacher/groups/{id}`

Needs `MY_SEASONS_UPDATE`. Its slots are free again. Refused when it already had a session.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/groups/01a2c88e-2704-71ef-8079-64c81adac480
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `GROUP_HAS_STUDENTS` | remove its students first | This group has students, so it cannot be deleted. Remove or move them first |
| 409 | `GROUP_HAS_SESSIONS` | it was taught, so it stays in the history | This group already held sessions, so it stays in the history and cannot be deleted |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="students-save"></a>

### Save who is in a group

`PUT /api/me/teacher/groups/{id}/students`

Needs `MY_SEASONS_UPDATE`. Send everyone: a student left out leaves the group. Choose from `GET /api/me/teacher/seasons/{id}/students`. A student is in one group of a season, so someone from another group moves here and keeps how they pay.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `students` | list of `StudentReference` | yes | at most 500 |

`StudentReference`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |

```http
PUT /api/me/teacher/groups/01a2c88e-2236-737c-9f0f-c314f020e640/students
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87"
    },
    {
      "kind": "CHILD",
      "id": "01a2c88e-224d-75be-8060-afe0ac970ade"
    }
  ]
}
```

#### Response

Status 200: `data` is [GroupDetailsResponse](#groupdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "group": {
      "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "teacher": {
        "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
        "fullName": "Hala Mostafa"
      },
      "name": "Prep 3 A",
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "seats": 12,
      "studentCount": 3,
      "slots": [
        {
          "id": "01a2c88e-2231-773b-a523-a4c97258ef72",
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
          "id": "01a2c88e-2231-7b2b-8518-cc12d54b126f",
          "day": "TUESDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        }
      ],
      "price": {
        "grade": "PREP_3",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
      }
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3",
        "paysFor": "FULL_YEAR",
        "paidInCash": true,
        "pricePerSession": 190
      },
      {
        "kind": "CHILD",
        "id": "01a2c88e-224d-75be-8060-afe0ac970ade",
        "fullName": "Omar Sayed",
        "grade": "PREP_3",
        "paysFor": "ONE_SESSION",
        "paidInCash": false,
        "pricePerSession": 220
      }
    ],
    "progress": {
      "sessionCount": 4,
      "attendancePercent": 83
    },
    "studentProgress": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
        "attendedCount": 4,
        "sessionCount": 4,
        "quizAverage": 7.0
      },
      {
        "kind": "CHILD",
        "id": "01a2c88e-224d-75be-8060-afe0ac970ade",
        "attendedCount": 4,
        "sessionCount": 4,
        "quizAverage": 7.5
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 404 | `NOT_YOUR_STUDENT` | not a student of this teacher | This is not one of your students |
| 409 | `GROUP_FULL` | more students than seats | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | they study in another grade | A group can only have students of its own grade |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_FULL` | more students than the plan allows; the text names the next plan and its price | The Free plan is full: it is for up to 20 students. The next plan is Start, for 149 EGP a month or 1,190 EGP a season |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |
| 409 | `BOOKING_OTHER_PRICE` | a student with a booking would move to a group with another grade, place or number of lessons a week | This student has a booking, so they can only move to a group with the same grade and place that meets as often |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="student-new"></a>

### Create a new student in a group

`POST /api/me/teacher/groups/{id}/students`

Needs `MY_SEASONS_UPDATE`. For a student who joined the teacher outside the app. The parent is invited on WhatsApp, and sees the student after signing up with this number. If the number already has a student with this name, that student is added. Different spellings of Arabic letters, such as أ and ا, are the same name. `STUDENT_IN_GROUP` names the group of this season that they are already in. To move them, use `PUT /{id}/students`. Only for approved teachers.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | yes | up to 75 characters |
| `lastName` | text | yes | up to 75 characters |
| `parentPhone` | text | yes |  |
| `paysFor` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | yes |  |
| `paidInCash` | true or false | no | left out means `false` |

```http
POST /api/me/teacher/groups/01a2c88e-2236-737c-9f0f-c314f020e640/students
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "firstName": "Yara",
  "lastName": "Hisham",
  "parentPhone": "01200000000",
  "paysFor": "ONE_SESSION",
  "paidInCash": false
}
```

#### Response

Status 201: `data` is [NewStudentResponse](#newstudentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "student": {
      "kind": "CHILD",
      "id": "01a2c88e-26d6-7960-a9d3-7e1697caa951",
      "fullName": "Yara Hisham",
      "grade": "PREP_3",
      "paysFor": "ONE_SESSION",
      "paidInCash": false,
      "pricePerSession": 220
    },
    "invitationSent": true,
    "group": {
      "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "teacher": {
        "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
        "fullName": "Hala Mostafa"
      },
      "name": "Prep 3 A",
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "seats": 12,
      "studentCount": 4,
      "slots": [
        {
          "id": "01a2c88e-2231-773b-a523-a4c97258ef72",
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
          "id": "01a2c88e-2231-7b2b-8518-cc12d54b126f",
          "day": "TUESDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        }
      ],
      "price": {
        "grade": "PREP_3",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
      }
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 400 | `INVALID_PHONE` | not a phone number | Enter an Egyptian mobile number, or include the country code, such as +201012345678 |
| 409 | `TEACHER_NOT_ACTIVE` | an admin has not approved the teacher | This teacher is not approved yet, or is suspended |
| 409 | `PARENT_NOT_ALLOWED` | the number is of a teacher, center or admin, or a suspended account | This number cannot be used for a parent. Ask them for another one |
| 409 | `STUDENT_IN_GROUP` | the student with this number and name is already in a group of this season. The message names it, and nothing changes. To move them, save the students of the group | This student is already in (Group name) |
| 409 | `STUDENT_OTHER_GRADE` | a student with this name studies in another grade | A group can only have students of its own grade |
| 409 | `GROUP_FULL` | no seat left | There are not enough seats in this group |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_FULL` | more students than the plan allows; the text names the next plan and its price | The Free plan is full: it is for up to 20 students. The next plan is Start, for 149 EGP a month or 1,190 EGP a season |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="student-save"></a>

### Change how a student pays

`PATCH /api/me/teacher/groups/{id}/students/{kind}/{studentId}`

Needs `MY_SEASONS_UPDATE`. Fields left out are not changed.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `kind` | path | `USER` \| `CHILD` | yes |  |
| `studentId` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `paysFor` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `paidInCash` | true or false | no |  |

```http
PATCH /api/me/teacher/groups/01a2c88e-2236-737c-9f0f-c314f020e640/students/CHILD/01a2c88e-2254-72ac-b9be-a6bac2b05d87
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "paysFor": "TERM",
  "paidInCash": true
}
```

#### Response

Status 200: `data` is [GroupStudentResponse](#groupstudentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "kind": "CHILD",
    "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
    "fullName": "Habiba Nasser",
    "grade": "PREP_3",
    "paysFor": "TERM",
    "paidInCash": true,
    "pricePerSession": 200
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 404 | `NOT_YOUR_STUDENT` | not in this group | This is not one of your students |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |
| 409 | `STUDENT_HAS_BOOKING` | `paidInCash` or how they pay cannot be changed by hand: mark the payments of the booking | This student has a booking. Use its payments, or end it first |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="student-remove"></a>

### Remove a student from a group

`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`

Needs `MY_SEASONS_UPDATE`. They stay a student of the teacher. With a booking, this ends it: paid sessions that were not used become a refund.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `kind` | path | `USER` \| `CHILD` | yes |  |
| `studentId` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/groups/01a2c88e-2236-737c-9f0f-c314f020e640/students/CHILD/01a2c88e-2254-72ac-b9be-a6bac2b05d87
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 404 | `NOT_YOUR_STUDENT` | not in this group | This is not one of your students |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="sess-today"></a>

### List my sessions of today

`GET /api/me/teacher/sessions/today`

Needs `MY_SESSIONS_READ`. Every slot of today in order of time. `session` is null until it is started. Also has a session that is still running since another day.

#### Request

```http
GET /api/me/teacher/sessions/today
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [TodaySessionResponse](#todaysessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "startTime": "10:00",
      "minutes": 90,
      "studentCount": 1,
      "session": null
    },
    {
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "startTime": "13:00",
      "minutes": 90,
      "studentCount": 1,
      "session": null
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="sess-start"></a>

### Start a session

`POST /api/me/teacher/groups/{id}/sessions`

Needs `MY_SESSIONS_UPDATE`. `startTime` is that of one of the group's slots of today. Everyone in the group is expected. Only one session can be running, and each slot can be started once a day. `SESSION_RUNNING` names the group whose session must be ended first. Only for approved teachers. Send the `startTime` that the list of today gave.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `startTime` | text | yes |  |

```http
POST /api/me/teacher/groups/01a2c88e-22b4-7641-9004-cb252208bf49/sessions
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "startTime": "10:00"
}
```

#### Response

Status 201: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-2732-7ba5-91b7-a1985446a18d",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.074296Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 0,
      "absentCount": 0,
      "quizTitle": null,
      "quizAverage": null,
      "greatCount": 0,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": null,
        "note": null,
        "mark": null,
        "behavior": null,
        "parentNote": null,
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `SESSION_NOT_TODAY` | no slot of the group starts then today | This group has no session at this time today |
| 409 | `SESSION_RUNNING` | names the group whose session must be ended first | The session of (Group name) is still running. End it first |
| 409 | `SESSION_ALREADY_HELD` | this slot was started today | This session was already held today |
| 409 | `TEACHER_NOT_ACTIVE` | an admin has not approved the teacher | This teacher is not approved yet, or is suspended |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="attendance-save"></a>

### Take attendance

`PUT /api/me/teacher/sessions/{id}/attendance`

Needs `MY_SESSIONS_UPDATE`. Can be corrected as often as needed, also after the session has ended, until the season ends. Students left out are not changed. Someone who joined the group after the start is added while the session is running.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `students` | list of `StudentAttendanceRequest` | yes | at least one; at most 500 |

`StudentAttendanceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `attendance` | `PRESENT` \| `LATE` \| `ABSENT` | yes |  |
| `note` | text | no | up to 500 characters; left out removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/attendance
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "attendance": "LATE",
      "note": "Ten minutes late"
    }
  ]
}
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": null,
      "quizAverage": null,
      "greatCount": 0,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": null,
        "behavior": null,
        "parentNote": null,
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="quiz-save"></a>

### Save the quiz marks of a session

`PUT /api/me/teacher/sessions/{id}/quiz`

Needs `MY_SESSIONS_UPDATE`. Out of 10. Can be corrected like the attendance. Students left out are not changed, and a null `mark` removes one.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `title` | text | no | up to 100 characters; left out removes it |
| `students` | list of `StudentMarkRequest` | yes | at least one; at most 500 |

`StudentMarkRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `mark` | number | no | 0 to 10; null removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/quiz
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "title": "Similar triangles",
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "mark": 8
    }
  ]
}
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 0,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": null,
        "parentNote": null,
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="behavior-save"></a>

### Save the behavior in a session

`PUT /api/me/teacher/sessions/{id}/behavior`

Needs `MY_SESSIONS_UPDATE`. Can be corrected like the attendance. Students left out are not changed, and a null `behavior` removes it.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `students` | list of `StudentBehaviorRequest` | yes | at least one; at most 500 |

`StudentBehaviorRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `behavior` | `GREAT` \| `GOOD` \| `NEEDS_CARE` | no | null removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/behavior
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "behavior": "GREAT"
    }
  ]
}
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 1,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": "GREAT",
        "parentNote": null,
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="report-save"></a>

### Send the report of a session to the parents

`PUT /api/me/teacher/sessions/{id}/report`

Needs `MY_SESSIONS_UPDATE`. From then on each parent sees the topic, the homework, and the mark, behavior and note of their own child. Sending it again corrects it. It does not end the session, and no message is sent to the phone yet.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `topic` | text | yes | up to 200 characters; what the lesson covered |
| `homework` | text | no | up to 500 characters |
| `homeworkDue` | date `2028-09-16` | no | not before the day of the session |
| `notes` | list of `ParentNoteRequest` | no | at most 500; for the parent of one student; students left out are not changed |

`ParentNoteRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `note` | text | no | up to 500 characters; up to 500 characters; null removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/report
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "topic": "Similar triangles",
  "homework": "Workbook page 42, questions 1 to 6",
  "homeworkDue": "2027-01-03",
  "notes": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "note": "Solved both proofs alone today."
    }
  ]
}
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "ENDED",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": "2026-12-30T20:04:49.111673Z",
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 1,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": "Similar triangles",
      "homework": "Workbook page 42, questions 1 to 6",
      "homeworkDue": "2027-01-03",
      "reportSentAt": "2026-12-30T20:04:49.118766Z"
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": "GREAT",
        "parentNote": "Solved both proofs alone today.",
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 400 | `INVALID_HOMEWORK_DATE` | it is due before the day of the session | The homework cannot be due before the day of the session |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="sess-end"></a>

### End a session

`POST /api/me/teacher/sessions/{id}/end`

Needs `MY_SESSIONS_UPDATE`. Needs the attendance of every student. Everything in it can still be corrected until the season ends.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/end
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "ENDED",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": "2026-12-30T20:04:49.111673Z",
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 1,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": "GREAT",
        "parentNote": null,
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 409 | `ATTENDANCE_MISSING` | a student has no attendance yet | Take the attendance of every student before you end the session |
| 409 | `SESSION_ENDED` | it has already ended | This session has already ended |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="sess-cancel"></a>

### Cancel a session started by mistake

`DELETE /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_UPDATE`. Only while it is running. The slot can then be started again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/sessions/01a2c88e-2732-7ba5-91b7-a1985446a18d
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 409 | `SESSION_ENDED` | it has already ended | This session has already ended |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="sess-list"></a>

### List my sessions

`GET /api/me/teacher/sessions`

Needs `MY_SESSIONS_READ`. Those that were started, the latest first, also of seasons that have ended.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `seasonId` | query | UUID | no |  |
| `groupId` | query | UUID | no |  |
| `status` | query | `RUNNING` \| `ENDED` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/sessions?seasonId=01a2c88e-2228-7574-aa4c-277a6dc015bd&page=0&size=20
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [SessionResponse](#sessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c88e-273e-74e9-a190-decd525bd612",
        "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "group": {
          "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
          "name": "Prep 3 Intensive"
        },
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "date": "2026-12-30",
        "startTime": "10:00",
        "minutes": 90,
        "status": "ENDED",
        "startedAt": "2026-12-30T20:04:49.085989Z",
        "endedAt": "2026-12-30T20:04:49.111673Z",
        "studentCount": 1,
        "presentCount": 0,
        "lateCount": 1,
        "absentCount": 0,
        "quizTitle": "Similar triangles",
        "quizAverage": 8.0,
        "greatCount": 1,
        "goodCount": 0,
        "needsCareCount": 0,
        "topic": "Similar triangles",
        "homework": "Workbook page 42, questions 1 to 6",
        "homeworkDue": "2027-01-03",
        "reportSentAt": "2026-12-30T20:04:49.118766Z"
      },
      {
        "id": "01a2c88e-2311-7578-b53f-0170d4b6bb0d",
        "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "group": {
          "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
          "name": "Prep 3 A"
        },
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "date": "2026-12-29",
        "startTime": "17:00",
        "minutes": 90,
        "status": "ENDED",
        "startedAt": "2026-12-29T15:00:00Z",
        "endedAt": "2026-12-29T16:30:00Z",
        "studentCount": 3,
        "presentCount": 2,
        "lateCount": 1,
        "absentCount": 0,
        "quizTitle": "Short quiz",
        "quizAverage": 8.0,
        "greatCount": 2,
        "goodCount": 1,
        "needsCareCount": 0,
        "topic": "Revision of the last lesson",
        "homework": "Workbook, the next two pages",
        "homeworkDue": "2027-01-05",
        "reportSentAt": "2026-12-29T16:30:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 35,
    "totalPages": 2
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="sess"></a>

### Get a session with its students

`GET /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_READ`. Their names and prices are those of the day of the session.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "ENDED",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": "2026-12-30T20:04:49.111673Z",
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 1,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": "Similar triangles",
      "homework": "Workbook page 42, questions 1 to 6",
      "homeworkDue": "2027-01-03",
      "reportSentAt": "2026-12-30T20:04:49.118766Z"
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": "GREAT",
        "parentNote": "Solved both proofs alone today.",
        "paysFor": "TERM",
        "pricePerSession": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
  "data": null,
  "errors": {}
}
```

<a id="student-attendance"></a>

### Get the attendance of a student

`GET /api/me/teacher/students/{studentId}/attendance`

Needs `MY_SESSIONS_READ`. Only in my sessions, the latest first, with the totals, marks, behavior and reports. `studentId` is of the user or child. Empty for someone who was in none.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `studentId` | path | UUID | yes |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/students/01a2c88e-22b7-74b8-af29-18211846acb1/attendance?page=0&size=20
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [AttendanceResponse](#attendanceresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "presentCount": 19,
    "lateCount": 6,
    "absentCount": 4,
    "quizAverage": 7.6,
    "greatCount": 17,
    "goodCount": 6,
    "needsCareCount": 2,
    "sessions": {
      "items": [
        {
          "id": "01a2c88e-273e-74e9-a190-decd525bd612",
          "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
          "teacher": {
            "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
            "fullName": "Hala Mostafa",
            "subjects": [
              "MATH",
              "PHYSICS"
            ]
          },
          "group": {
            "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
            "name": "Prep 3 Intensive"
          },
          "date": "2026-12-30",
          "startTime": "10:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "LATE",
          "note": "Ten minutes late",
          "mark": 8,
          "behavior": "GREAT",
          "topic": "Similar triangles",
          "homework": "Workbook page 42, questions 1 to 6",
          "homeworkDue": "2027-01-03",
          "parentNote": "Solved both proofs alone today.",
          "reportSentAt": "2026-12-30T20:04:49.118766Z"
        },
        {
          "id": "01a2c88e-2311-7dc6-b7cb-686989490945",
          "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
          "teacher": {
            "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
            "fullName": "Hala Mostafa",
            "subjects": [
              "MATH",
              "PHYSICS"
            ]
          },
          "group": {
            "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
            "name": "Prep 3 Intensive"
          },
          "date": "2026-12-29",
          "startTime": "13:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "PRESENT",
          "note": null,
          "mark": 10,
          "behavior": "GREAT",
          "topic": "Revision of the last lesson",
          "homework": "Workbook, the next two pages",
          "homeworkDue": "2027-01-05",
          "parentNote": null,
          "reportSentAt": "2026-12-29T12:30:00Z"
        }
      ],
      "page": 0,
      "size": 20,
      "totalItems": 29,
      "totalPages": 2
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="plan"></a>

### Get my plan

`GET /api/me/teacher/plan`

Needs `MY_SEASONS_READ`. With how many students I have, and which of my groups are open. While `limitsOn` is false nothing is refused. In the 7 days after a plan (`ended`) only adding students is refused.

#### Request

```http
GET /api/me/teacher/plan
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [TeacherPlanResponse](#teacherplanresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "limitsOn": false,
    "plan": {
      "code": "START",
      "maxStudents": 60,
      "monthlyPrice": 149,
      "seasonPrice": 1190
    },
    "period": "MONTH",
    "startDate": "2026-12-31",
    "endDate": "2027-01-30",
    "price": 149,
    "store": "GOOGLE_PLAY",
    "renews": true,
    "studentCount": 2,
    "studentsLeft": 58,
    "canOpenOldSeasons": true,
    "mustChooseGroups": false,
    "canChooseGroups": false,
    "ended": null,
    "groups": [
      {
        "id": "01a2cb1b-b616-70fd-a680-4b4fc3d77059",
        "name": "Secondary 1 English",
        "studentCount": 0,
        "status": "OPEN",
        "kept": true,
        "paidUntil": null
      },
      {
        "id": "01a2cb1b-b61d-7f70-a4a0-8ced12e0773f",
        "name": "Secondary 2 French",
        "studentCount": 0,
        "status": "OPEN",
        "kept": true,
        "paidUntil": null
      }
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="plans"></a>

### List the plans I can choose

`GET /api/me/teacher/plans`

Needs `MY_SEASONS_READ`. From the smallest to the biggest, with what is left to pay for each, and which product to buy in the store. Show the price of the store itself: for a bigger plan in the middle of a month, only the store knows it. Never the free plan.

#### Request

```http
GET /api/me/teacher/plans
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [PlanChoiceResponse](#planchoiceresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "code": "START",
      "maxStudents": 60,
      "monthlyPrice": 149,
      "seasonPrice": 1190,
      "seasonSaving": 2,
      "monthlyDue": 149,
      "seasonDue": 1190,
      "bigger": true,
      "monthProduct": "start_month",
      "seasonProduct": "start_season"
    },
    {
      "code": "PLUS",
      "maxStudents": 150,
      "monthlyPrice": 249,
      "seasonPrice": 1990,
      "seasonSaving": 2,
      "monthlyDue": 249,
      "seasonDue": 1990,
      "bigger": true,
      "monthProduct": "plus_month",
      "seasonProduct": "plus_season"
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="plan-stores"></a>

### See where I can buy a plan

`GET /api/me/teacher/plan/stores`

Needs `MY_SEASONS_READ`.

#### Request

```http
GET /api/me/teacher/plan/stores
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BuyingResponse](#buyingresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "stores": [
      "GOOGLE_PLAY",
      "APP_STORE"
    ],
    "accountToken": "01a2cb1b-af20-7c66-9929-4ae93dd575db"
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="plan-buy"></a>

### Say that I bought a plan in a store

`POST /api/me/teacher/plan/purchases`

Needs `MY_SEASONS_UPDATE`. The backend asks the store, and only then starts the plan. It can be sent again at any time, to look again or to restore a purchase. On Google Play the backend also acknowledges or consumes the purchase, so the app must not do that. In the App Store the app finishes the transaction after this answer. This example is put together, because it needs a real purchase.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes |  |
| `productId` | text | yes | up to 100 characters |
| `token` | text | yes | up to 500 characters; From the store: the `purchaseToken` of Google Play, or the transaction ID of the App Store |

```http
POST /api/me/teacher/plan/purchases
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "store": "GOOGLE_PLAY",
  "productId": "start_month",
  "token": "kdjcpfmgflmhoaajbfhhhhfn.AO-J1Oy..."
}
```

#### Response

Status 200: `data` is [ConfirmedPurchaseResponse](#confirmedpurchaseresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "status": "PAID",
    "started": true,
    "needsReview": false,
    "plan": {
      "limitsOn": false,
      "plan": {
        "code": "START",
        "maxStudents": 60,
        "monthlyPrice": 149,
        "seasonPrice": 1190
      },
      "period": "MONTH",
      "startDate": "2026-12-31",
      "endDate": "2027-01-30",
      "price": 149,
      "store": "GOOGLE_PLAY",
      "renews": true,
      "studentCount": 2,
      "studentsLeft": 58,
      "canOpenOldSeasons": true,
      "mustChooseGroups": false,
      "canChooseGroups": false,
      "ended": null,
      "groups": [
        {
          "id": "01a2cb1b-b616-70fd-a680-4b4fc3d77059",
          "name": "Secondary 1 English",
          "studentCount": 0,
          "status": "OPEN",
          "kept": true,
          "paidUntil": null
        },
        {
          "id": "01a2cb1b-b61d-7f70-a4a0-8ced12e0773f",
          "name": "Secondary 2 French",
          "studentCount": 0,
          "status": "OPEN",
          "kept": true,
          "paidUntil": null
        }
      ]
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | `productId` is not one of ours | Some fields are not valid |
| 404 | `STORE_PURCHASE_NOT_FOUND` | the store does not know the `token` | The store does not know this purchase |
| 409 | `STORE_PURCHASE_TAKEN` | it belongs to another account | This purchase belongs to another account |
| 409 | `STORE_TEST_PURCHASE` | test purchases are switched off in the dashboard | This is a test purchase, which does not count here |
| 503 | `STORE_UNAVAILABLE` | the store is off, or does not answer: send it again later | The store cannot be reached right now. If you have paid, your plan starts by itself later |

For example, status 400:

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are not valid",
  "data": null,
  "errors": {}
}
```

<a id="plan-payments"></a>

### List what I paid for my plans

`GET /api/me/teacher/plan/payments`

Needs `MY_SEASONS_READ`. The latest first. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/plan/payments
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [PlanPaymentResponse](#planpaymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2cb1b-ee89-70e5-9a67-2bc8ad9f5b42",
        "store": "GOOGLE_PLAY",
        "plan": "START",
        "period": "MONTH",
        "amount": 149.0,
        "currency": "EGP",
        "paidAt": "2026-12-31T07:58:55Z",
        "orderId": "TEST-0001",
        "refundedAt": null
      },
      {
        "id": "01a2cb35-9937-70f1-9a30-09c23649b750",
        "store": null,
        "plan": "START",
        "period": "MONTH",
        "amount": 149.0,
        "currency": "EGP",
        "paidAt": "2026-12-31T08:26:57.206903Z",
        "orderId": null,
        "refundedAt": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 2,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="plan-keep"></a>

### Choose which groups to keep after my plan ended

`PUT /api/me/teacher/plan/groups`

Needs `MY_SEASONS_UPDATE`. Only while `canChooseGroups` is true. The groups left out finish the sessions that are paid, and can then only be read until I have a bigger plan. Until `renewUntil` the choice can be changed, and does not count yet.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `groupIds` | list of UUID | yes | at most 500 |

```http
PUT /api/me/teacher/plan/groups
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "groupIds": [
    "01a2c96a-f44d-774b-abe0-f540d5406c80"
  ]
}
```

#### Response

Status 200: `data` is [TeacherPlanResponse](#teacherplanresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "limitsOn": true,
    "plan": {
      "code": "FREE",
      "maxStudents": 3,
      "monthlyPrice": 0,
      "seasonPrice": 0
    },
    "period": null,
    "startDate": null,
    "endDate": null,
    "price": null,
    "studentCount": 3,
    "studentsLeft": 0,
    "canOpenOldSeasons": false,
    "mustChooseGroups": false,
    "canChooseGroups": false,
    "ended": null,
    "groups": [
      {
        "id": "01a2c96a-f587-7024-8e9a-45ed3edcf193",
        "name": "Prep 1 A",
        "studentCount": 0,
        "status": "READ_ONLY",
        "kept": false,
        "paidUntil": null
      },
      {
        "id": "01a2c96a-f47e-7f26-884b-d9702247e765",
        "name": "Prep 2 B",
        "studentCount": 1,
        "status": "READ_ONLY",
        "kept": false,
        "paidUntil": null
      }
    ],
    "store": null,
    "renews": false
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 409 | `PLAN_NOTHING_TO_CHOOSE` | `canChooseGroups` is false | There are no groups to choose now |
| 409 | `PLAN_TOO_MANY_KEPT` | more students in them than the plan allows | These groups have 25 students, but the plan is for up to 20 |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |

For example, status 409:

```json
{
  "success": false,
  "code": "PLAN_NOTHING_TO_CHOOSE",
  "message": "There are no groups to choose now",
  "data": null,
  "errors": {}
}
```

<a id="t-bookings"></a>

### List the requests and bookings of parents

`GET /api/me/teacher/bookings`

Needs `MY_EARNINGS_READ`. The latest first. `search` matches part of the name of the student or parent. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `studentId` | query | UUID | no |  |
| `status` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/bookings?status=WAITING
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [BookingResponse](#bookingresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "status": "WAITING",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "kind": "CHILD",
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr",
          "grade": "PREP_2"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "place": "CENTER",
        "slots": [
          {
            "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
            "day": "SUNDAY",
            "date": null,
            "startTime": "16:00",
            "minutes": 90
          },
          {
            "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
            "day": "MONDAY",
            "date": "2027-01-04",
            "startTime": "16:00",
            "minutes": 90
          }
        ],
        "length": "TERM",
        "sessions": 17,
        "price": 180,
        "total": 3060,
        "asked": null,
        "address": null,
        "note": "She is shy at first.",
        "createdAt": "2026-12-31T00:34:06.903264Z",
        "answerBy": "2027-01-01T00:34:06.903114Z",
        "closedAt": null,
        "declineReason": null,
        "message": null,
        "suggestedGroup": null,
        "firstDate": null,
        "lastDate": null,
        "paid": 0,
        "notPaid": 0,
        "late": false,
        "payWith": "CASH",
        "payBy": null
      },
      {
        "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
        "status": "WAITING",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "kind": "CHILD",
          "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
          "fullName": "حمزة خالد",
          "grade": "PREP_1"
        },
        "group": {
          "id": "01a2c982-a04f-7743-b9ba-1af77cb8987a",
          "name": "Prep 1 A"
        },
        "place": "CENTER",
        "slots": [
          {
            "id": "01a2c982-a04b-7b85-8a85-430cbbbc75e0",
            "day": "SATURDAY",
            "date": null,
            "startTime": "20:00",
            "minutes": 60
          },
          {
            "id": "01a2c982-a04b-7ca3-b022-76d27e9390ec",
            "day": "MONDAY",
            "date": null,
            "startTime": "20:00",
            "minutes": 60
          }
        ],
        "length": "ONE_SESSION",
        "sessions": 1,
        "price": 180,
        "total": 180,
        "asked": null,
        "address": null,
        "note": null,
        "createdAt": "2026-12-31T00:32:04.366563Z",
        "answerBy": "2027-02-28T22:00:00Z",
        "closedAt": null,
        "declineReason": null,
        "message": null,
        "suggestedGroup": null,
        "firstDate": null,
        "lastDate": null,
        "paid": 0,
        "notPaid": 0,
        "late": false,
        "payWith": "CASH",
        "payBy": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 2,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="t-booking"></a>

### Get a booking with its payments and refunds

`GET /api/me/teacher/bookings/{id}`

Needs `MY_EARNINGS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/bookings/01a2c984-b3b7-73be-b64a-4b79c8ae2860
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "WAITING",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
          "day": "MONDAY",
          "date": "2027-01-04",
          "startTime": "16:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 17,
      "price": 180,
      "total": 3060,
      "asked": null,
      "address": null,
      "note": "She is shy at first.",
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": null,
      "lastDate": null,
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |

For example, status 404:

```json
{
  "success": false,
  "code": "BOOKING_NOT_FOUND",
  "message": "Booking not found",
  "data": null,
  "errors": {}
}
```

<a id="t-accept"></a>

### Accept a request

`POST /api/me/teacher/bookings/{id}/accept`

Needs `MY_EARNINGS_UPDATE`. The student joins the group at once and the seat is theirs. The first payment is due at the first lesson. If the parent asked for free times, first make a group with exactly these and send its `groupId`. When my plan is full the request keeps waiting. Send `{}` when the parent asked for a group.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `groupId` | UUID | no | Needed when the parent asked for free times: the group that has exactly these |

```http
POST /api/me/teacher/bookings/01a2c984-b3b7-73be-b64a-4b79c8ae2860/accept
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{}
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "ACCEPTED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
          "day": "MONDAY",
          "date": "2027-01-04",
          "startTime": "16:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 17,
      "price": 180,
      "total": 3060,
      "asked": null,
      "address": null,
      "note": "She is shy at first.",
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 0,
      "notPaid": 3060,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b3ed-76ac-b445-d64e1e37f4d5",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 1,
        "sessions": 5,
        "missed": 0,
        "price": 180,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03",
        "seatKeptUntil": "2027-01-10",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 180,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30",
        "seatKeptUntil": "2027-02-06",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |
| 409 | `BOOKING_NOT_WAITING` | answered, cancelled or closed by itself already | This request has already been answered or closed |
| 400 | `VALIDATION_FAILED` | the parent asked for free times and `groupId` is missing | Some fields are not valid |
| 409 | `BOOKING_OTHER_GROUP` | the group has other times or another place than the parent asked for | This group has other times than the parent asked for. Offer it to the parent instead |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `GROUP_FULL` | the seats are taken, or held for others | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |
| 409 | `PLAN_FULL` | more students than the plan allows; the text names the next plan and its price | The Free plan is full: it is for up to 20 students. The next plan is Start, for 149 EGP a month or 1,190 EGP a season |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "BOOKING_NOT_FOUND",
  "message": "Booking not found",
  "data": null,
  "errors": {}
}
```

<a id="t-offer"></a>

### Offer another group

`POST /api/me/teacher/bookings/{id}/offer`

Needs `MY_EARNINGS_UPDATE`. The parent has 24 hours to agree, and the seat is held until then. The price is that of the offered group. `asked` in the answer has what the parent asked for first.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `groupId` | UUID | yes |  |

```http
POST /api/me/teacher/bookings/01a2c982-d50e-78bc-ab12-8aa5c85ca6c3/offer
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "groupId": "01a2c982-9f55-7b3f-943c-1860b08895e2"
}
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
      "status": "OFFERED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
        "fullName": "خالد عبد الله"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
        "fullName": "حمزة خالد",
        "grade": "PREP_1"
      },
      "group": {
        "id": "01a2c982-9f55-7b3f-943c-1860b08895e2",
        "name": "Private"
      },
      "place": "STUDENT_HOME",
      "slots": [
        {
          "id": "01a2c982-9f52-7408-8656-90d3bd890698",
          "day": "WEDNESDAY",
          "date": null,
          "startTime": "19:00",
          "minutes": 60
        }
      ],
      "length": "ONE_SESSION",
      "sessions": 1,
      "price": 230,
      "total": 230,
      "asked": {
        "place": "CENTER",
        "slots": [
          {
            "id": "01a2c982-a04b-7b85-8a85-430cbbbc75e0",
            "day": "SATURDAY",
            "date": null,
            "startTime": "20:00",
            "minutes": 60
          },
          {
            "id": "01a2c982-a04b-7ca3-b022-76d27e9390ec",
            "day": "MONDAY",
            "date": null,
            "startTime": "20:00",
            "minutes": 60
          }
        ],
        "sessions": 1,
        "price": 180,
        "total": 180
      },
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:32:04.366563Z",
      "answerBy": "2027-01-01T00:34:07.156600Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": null,
      "lastDate": null,
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |
| 409 | `BOOKING_NOT_WAITING` | answered, cancelled or closed by itself already | This request has already been answered or closed |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `GROUP_FULL` | the seats are taken, or held for others | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |
| 409 | `BOOKING_NO_PRICE` | the teacher has no price for this grade and place | The teacher has not set a price for this grade at this place |

For example, status 404:

```json
{
  "success": false,
  "code": "BOOKING_NOT_FOUND",
  "message": "Booking not found",
  "data": null,
  "errors": {}
}
```

<a id="t-decline"></a>

### Decline a request

`POST /api/me/teacher/bookings/{id}/decline`

Needs `MY_EARNINGS_UPDATE`. The parent sees the reason, the message and the group to ask for instead. It cannot be undone: the parent can ask again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `reason` | `FULL` \| `TOO_FAR` \| `OTHER_GRADE` \| `NO_NEW_STUDENTS` \| `OTHER` | yes |  |
| `message` | text | no | up to 500 characters |
| `suggestedGroupId` | UUID | no | A group that the parent can ask for instead |

```http
POST /api/me/teacher/bookings/01a2c982-d4f1-77ef-952f-1e134121f764/decline
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "reason": "FULL",
  "message": "Try again next term, please."
}
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c982-d4f1-77ef-952f-1e134121f764",
      "status": "DECLINED",
      "teacher": {
        "id": "01a2c982-9db5-7b37-a290-7c8d31a47e23",
        "fullName": "Nour Samir"
      },
      "parent": {
        "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
        "fullName": "خالد عبد الله"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9c94-798d-a2e8-51e12d814181",
        "fullName": "سلمى خالد",
        "grade": "SEC_1"
      },
      "group": {
        "id": "01a2c982-a09b-7599-967b-8b0b98952d49",
        "name": "Secondary 1 Maths"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-a097-793b-88b6-7719b7eb0563",
          "day": "SATURDAY",
          "date": null,
          "startTime": "09:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-a097-7a49-a999-4f0d272d719a",
          "day": "SATURDAY",
          "date": null,
          "startTime": "11:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 96,
      "price": 160,
      "total": 15360,
      "asked": null,
      "address": null,
      "note": "She needs help with algebra.",
      "createdAt": "2026-12-31T00:32:04.337524Z",
      "answerBy": "2027-02-28T22:00:00Z",
      "closedAt": "2026-12-31T00:34:07.221468Z",
      "declineReason": "FULL",
      "message": "Try again next term, please.",
      "suggestedGroup": null,
      "firstDate": null,
      "lastDate": null,
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |
| 409 | `BOOKING_NOT_WAITING` | answered, cancelled or closed by itself already | This request has already been answered or closed |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |

For example, status 404:

```json
{
  "success": false,
  "code": "BOOKING_NOT_FOUND",
  "message": "Booking not found",
  "data": null,
  "errors": {}
}
```

<a id="t-end"></a>

### End a booking

`POST /api/me/teacher/bookings/{id}/end`

Needs `MY_EARNINGS_UPDATE`. The student leaves the group. Sessions that were paid and not used become a refund, and those that were used and not paid are still to be paid. Removing the student from the group does the same. It cannot be undone.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/bookings/01a2c984-b3b7-73be-b64a-4b79c8ae2860/end
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "ENDED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
          "day": "MONDAY",
          "date": "2027-01-04",
          "startTime": "16:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 17,
      "price": 180,
      "total": 3060,
      "asked": null,
      "address": null,
      "note": "She is shy at first.",
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": "2026-12-31T00:34:07.065495Z",
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 900,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b3ed-76ac-b445-d64e1e37f4d5",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 1,
        "sessions": 5,
        "missed": 0,
        "price": 180,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03",
        "seatKeptUntil": "2027-01-10",
        "status": "PAID",
        "method": "CASH",
        "paidAt": "2026-12-31T00:34:07.017855Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
      },
      {
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 180,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30",
        "seatKeptUntil": "2027-02-06",
        "status": "CANCELLED",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [
      {
        "id": "01a2c984-b459-7656-8888-ee5683087984",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "sessions": 5,
        "amount": 900,
        "status": "TO_REFUND",
        "method": null,
        "createdAt": "2026-12-31T00:34:07.065438Z",
        "refundedAt": null
      }
    ],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |
| 409 | `BOOKING_CLOSED` | it has ended | This booking is closed |

For example, status 404:

```json
{
  "success": false,
  "code": "BOOKING_NOT_FOUND",
  "message": "Booking not found",
  "data": null,
  "errors": {}
}
```

<a id="t-assign"></a>

### Make a booking for a student in my group

`POST /api/me/teacher/groups/{groupId}/students/{kind}/{studentId}/booking`

Needs `MY_EARNINGS_UPDATE`. For someone I put in the group myself, so that their payments are kept too. It has the price of now and starts with the next lesson. `kind` and `studentId` are those in the group.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `groupId` | path | UUID | yes |  |
| `kind` | path | `USER` \| `CHILD` | yes |  |
| `studentId` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | yes |  |
| `sessions` | number | no | Only for `SEVERAL_SESSIONS`, and needed then |

```http
POST /api/me/teacher/groups/01a2c982-9ef4-7b02-bd92-04be3ed48a61/students/CHILD/01a2c982-9f21-7b58-b4cb-11411102eef0/booking
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "length": "SEVERAL_SESSIONS",
  "sessions": 4
}
```

#### Response

Status 201: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c984-b5c3-7bd7-9d7e-633de9dd45ca",
      "status": "ACCEPTED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9f1f-74e5-b4a4-67bf0a398652",
        "fullName": ""
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9f21-7b58-b4cb-11411102eef0",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3"
      },
      "group": {
        "id": "01a2c982-9ef4-7b02-bd92-04be3ed48a61",
        "name": "Prep 3 A"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9eee-738d-801a-d54111b99337",
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9eee-75ae-8ed6-efd70cab293b",
          "day": "TUESDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        }
      ],
      "length": "SEVERAL_SESSIONS",
      "sessions": 4,
      "price": 210,
      "total": 840,
      "asked": null,
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:34:07.427775Z",
      "answerBy": "2026-12-31T00:34:07.427387Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-02",
      "lastDate": "2027-01-12",
      "paid": 0,
      "notPaid": 840,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b5c7-772b-b576-c52b85a8d721",
        "bookingId": "01a2c984-b5c3-7bd7-9d7e-633de9dd45ca",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9f1f-74e5-b4a4-67bf0a398652",
          "fullName": ""
        },
        "student": {
          "id": "01a2c982-9f21-7b58-b4cb-11411102eef0",
          "fullName": "Habiba Nasser"
        },
        "group": {
          "id": "01a2c982-9ef4-7b02-bd92-04be3ed48a61",
          "name": "Prep 3 A"
        },
        "number": 1,
        "sessions": 4,
        "missed": 0,
        "price": 210,
        "amount": 840,
        "firstDate": "2027-01-02",
        "lastDate": "2027-01-12",
        "dueDate": "2027-01-02",
        "seatKeptUntil": "2027-01-09",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 404 | `NOT_YOUR_STUDENT` | not in this group | This is not one of your students |
| 409 | `BOOKING_EXISTS` | they have a booking or a request with this teacher in this season | This student already has a booking or a request with this teacher |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |
| 409 | `BOOKING_NO_PRICE` | the teacher has no price for this grade and place | The teacher has not set a price for this grade at this place |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="t-payments"></a>

### List my payments

`GET /api/me/teacher/payments`

Needs `MY_EARNINGS_READ`. In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `studentId` | query | UUID | no |  |
| `status` | query | `DUE` \| `LATE` \| `PAID` \| `NO_CHARGE` \| `CANCELLED` | no |  |
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/payments?status=PAID
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [PaymentResponse](#paymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c984-b3ed-76ac-b445-d64e1e37f4d5",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 1,
        "sessions": 5,
        "missed": 0,
        "price": 180,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03",
        "seatKeptUntil": "2027-01-10",
        "status": "PAID",
        "method": "CASH",
        "paidAt": "2026-12-31T00:34:07.017855Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
      },
      {
        "id": "01a2c982-d401-7ef9-a8cb-043d87dbf4cf",
        "bookingId": "01a2c982-d3ed-771e-bdd5-44c20558eed1",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c4f-752f-8b41-e74ef1b9a37c",
          "fullName": "Nadia Kamel"
        },
        "student": {
          "id": "01a2c982-9c52-7435-a8ab-1ad874277f41",
          "fullName": "Ziad Hassan"
        },
        "group": {
          "id": "01a2c982-9ef4-7b02-bd92-04be3ed48a61",
          "name": "Prep 3 A"
        },
        "number": 1,
        "sessions": 8,
        "missed": 0,
        "price": 200,
        "amount": 1600,
        "firstDate": "2027-01-02",
        "lastDate": "2027-01-26",
        "dueDate": "2027-01-02",
        "seatKeptUntil": "2027-01-09",
        "status": "PAID",
        "method": "CASH",
        "paidAt": "2026-12-31T00:32:04.133588Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 2,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="t-totals"></a>

### Get my totals

`GET /api/me/teacher/payments/totals`

Needs `MY_EARNINGS_READ`. `from` and `to` only limit what was received and refunded, such as a month.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |

```http
GET /api/me/teacher/payments/totals?from=2026-12-01&to=2026-12-31
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [MoneyResponse](#moneyresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "received": 2500,
    "notPaid": 0,
    "upcoming": 5640,
    "toRefund": 900,
    "refunded": 0
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="t-paid"></a>

### Mark a payment as paid

`POST /api/me/teacher/payments/{id}/paid`

Needs `MY_EARNINGS_UPDATE`. The cash arrived. I and the time are saved with it.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/payments/01a2c984-b3ed-76ac-b445-d64e1e37f4d5/paid
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "CONFIRMED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
          "day": "MONDAY",
          "date": "2027-01-04",
          "startTime": "16:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 17,
      "price": 180,
      "total": 3060,
      "asked": null,
      "address": null,
      "note": "She is shy at first.",
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 900,
      "notPaid": 2160,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b3ed-76ac-b445-d64e1e37f4d5",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 1,
        "sessions": 5,
        "missed": 0,
        "price": 180,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03",
        "seatKeptUntil": "2027-01-10",
        "status": "PAID",
        "method": "CASH",
        "paidAt": "2026-12-31T00:34:06.977086Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
      },
      {
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 180,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30",
        "seatKeptUntil": "2027-02-06",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_DUE` | it is paid, or not needed any more | This payment is already paid or is not needed any more |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-undo"></a>

### Undo that a payment is paid

`DELETE /api/me/teacher/payments/{id}/paid`

Needs `MY_EARNINGS_UPDATE`. Not after the student has left.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/payments/01a2c984-b3ed-76ac-b445-d64e1e37f4d5/paid
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "ACCEPTED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
          "day": "MONDAY",
          "date": "2027-01-04",
          "startTime": "16:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 17,
      "price": 180,
      "total": 3060,
      "asked": null,
      "address": null,
      "note": "She is shy at first.",
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 0,
      "notPaid": 3060,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b3ed-76ac-b445-d64e1e37f4d5",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 1,
        "sessions": 5,
        "missed": 0,
        "price": 180,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03",
        "seatKeptUntil": "2027-01-10",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 180,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30",
        "seatKeptUntil": "2027-02-06",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_PAID` | it is not marked as paid | This payment is not marked as paid |
| 409 | `PAYMENT_ONLINE` | it was paid online | This was paid online, so it cannot be undone here |
| 409 | `BOOKING_CLOSED` | it has ended | This booking is closed |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-ways"></a>

### See how parents can pay me

`GET /api/me/teacher/ways-to-pay`

Needs `MY_EARNINGS_READ`.

#### Request

```http
GET /api/me/teacher/ways-to-pay
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [WaysToPayResponse](#waystopayresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "cash": true,
    "online": true,
    "wantsOnline": true,
    "account": {
      "kind": "WALLET",
      "ending": "0001",
      "holderName": "Hala Mostafa",
      "status": "CHECKED",
      "rejectReason": null,
      "sentAt": "2026-12-31T01:08:01.204071Z",
      "checkedAt": "2026-12-31T01:08:01.227987Z"
    }
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="t-ways-save"></a>

### Choose how parents can pay me

`PUT /api/me/teacher/ways-to-pay`

Needs `MY_EARNINGS_UPDATE`. At least one must stay on, and `online` needs a checked account. Bookings that were made already stay as they are.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `cash` | true or false | yes |  |
| `online` | true or false | yes |  |

```http
PUT /api/me/teacher/ways-to-pay
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "cash": true,
  "online": true
}
```

#### Response

Status 200: `data` is [WaysToPayResponse](#waystopayresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "cash": true,
    "online": true,
    "wantsOnline": true,
    "account": {
      "kind": "WALLET",
      "ending": "0001",
      "holderName": "Hala Mostafa",
      "status": "CHECKED",
      "rejectReason": null,
      "sentAt": "2026-12-31T01:08:01.204071Z",
      "checkedAt": "2026-12-31T01:08:01.227987Z"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | both are off | Some fields are not valid |
| 409 | `PAYOUT_ACCOUNT_NOT_CHECKED` | `online` is true before the account is `CHECKED` | Parents can only pay online after your account is checked |

For example, status 400:

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are not valid",
  "data": null,
  "errors": {}
}
```

<a id="t-payout"></a>

### Send the account that gets my online money

`PUT /api/me/teacher/payout-account`

Needs `MY_EARNINGS_UPDATE`. An admin registers it with the payment company first. After a change it is checked again, and parents can only pay in cash until then. The whole number never comes back, only its last four digits.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `WALLET` \| `BANK` | yes |  |
| `number` | text | yes | up to 60 characters; The mobile number of a wallet, or the IBAN of a bank account in Egypt |
| `holderName` | text | yes | up to 160 characters; As it is on the national ID of the teacher |

```http
PUT /api/me/teacher/payout-account
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "kind": "WALLET",
  "number": "01000000001",
  "holderName": "Hala Mostafa"
}
```

#### Response

Status 200: `data` is [WaysToPayResponse](#waystopayresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "cash": true,
    "online": false,
    "wantsOnline": true,
    "account": {
      "kind": "WALLET",
      "ending": "0001",
      "holderName": "Hala Mostafa",
      "status": "CHECKING",
      "rejectReason": null,
      "sentAt": "2026-12-31T01:08:01.204071Z",
      "checkedAt": null
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_WALLET` | not an Egyptian mobile number | Enter the Egyptian mobile number of the wallet |
| 400 | `INVALID_IBAN` | not an Egyptian IBAN, or a digit is wrong | Enter the IBAN of an Egyptian bank account: EG and 27 digits |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_WALLET",
  "message": "Enter the Egyptian mobile number of the wallet",
  "data": null,
  "errors": {}
}
```

<a id="t-online"></a>

### List what parents paid me online

`GET /api/me/teacher/online-payments`

Needs `MY_EARNINGS_READ`. The latest first. `amount` is what the parent paid: the payment company takes its fee from it and sends the rest. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/online-payments
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [OnlinePaymentRow](#onlinepaymentrow).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "payment": {
          "id": "395bd701-6d96-49f0-8474-7682542ea66c",
          "paymentId": "01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8",
          "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
          "way": "CARD",
          "amount": 900,
          "status": "PAID",
          "checkoutUrl": null,
          "expiresAt": "2026-12-31T02:08:01.660355Z",
          "paidAt": "2026-12-31T01:08:01.733985Z",
          "cardEnding": "2346",
          "receiptNumber": "901501512",
          "needsReview": false
        },
        "teacher": {
          "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c9a2-aff6-7435-89e0-442a43819d0a",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
          "fullName": "Lina Badr"
        },
        "gateway": "PAYMOB"
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 1,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="t-more-time"></a>

### Give more time for a late payment

`POST /api/me/teacher/payments/{id}/more-time`

Needs `MY_EARNINGS_UPDATE`. The seat is kept for 7 days from today.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/payments/01a2c982-d4c4-74a7-b38b-eff2ec622aab/more-time
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c982-d4be-7c04-ad72-a73a99c03939",
      "status": "ACCEPTED",
      "teacher": {
        "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
        "fullName": "Dina Rashad"
      },
      "parent": {
        "id": "01a2c982-9cd2-711e-b854-f48d81670688",
        "fullName": "Mervat Selim"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
        "fullName": "Adam Selim",
        "grade": "SEC_3"
      },
      "group": {
        "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
        "name": "Secondary 3 English"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f84-77a9-bd29-2a81d33698db",
          "day": "FRIDAY",
          "date": null,
          "startTime": "18:00",
          "minutes": 120
        }
      ],
      "length": "FULL_YEAR",
      "sessions": 31,
      "price": 260,
      "total": 8060,
      "asked": null,
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:32:04.286785Z",
      "answerBy": "2026-12-31T00:32:04.286199Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-01",
      "lastDate": "2027-07-30",
      "paid": 0,
      "notPaid": 8060,
      "late": true,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c982-d4c4-74a7-b38b-eff2ec622aab",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 1,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-01",
        "lastDate": "2027-01-22",
        "dueDate": "2026-12-28",
        "seatKeptUntil": "2027-01-07",
        "status": "LATE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c982-d4c4-7676-9089-9df6f71bae24",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-29",
        "lastDate": "2027-02-19",
        "dueDate": "2027-01-28",
        "seatKeptUntil": "2027-02-04",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_LATE` | it is not due yet, or not needed any more | This payment is not late |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-free-seat"></a>

### Free the seat of a late payment

`POST /api/me/teacher/payments/{id}/free-seat`

Needs `MY_EARNINGS_UPDATE`. Only after `seatKeptUntil`. The student leaves the group. It cannot be undone.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/payments/01a2c982-d4c4-74a7-b38b-eff2ec622aab/free-seat
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c982-d4be-7c04-ad72-a73a99c03939",
      "status": "NOT_PAID",
      "teacher": {
        "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
        "fullName": "Dina Rashad"
      },
      "parent": {
        "id": "01a2c982-9cd2-711e-b854-f48d81670688",
        "fullName": "Mervat Selim"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
        "fullName": "Adam Selim",
        "grade": "SEC_3"
      },
      "group": {
        "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
        "name": "Secondary 3 English"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f84-77a9-bd29-2a81d33698db",
          "day": "FRIDAY",
          "date": null,
          "startTime": "18:00",
          "minutes": 120
        }
      ],
      "length": "FULL_YEAR",
      "sessions": 31,
      "price": 260,
      "total": 8060,
      "asked": null,
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:32:04.286785Z",
      "answerBy": "2026-12-31T00:32:04.286199Z",
      "closedAt": "2026-12-31T00:34:07.371687Z",
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-01",
      "lastDate": "2027-07-30",
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c982-d4c4-74a7-b38b-eff2ec622aab",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 1,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-01",
        "lastDate": "2027-01-22",
        "dueDate": "2026-12-19",
        "seatKeptUntil": "2026-12-26",
        "status": "CANCELLED",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c982-d4c4-7676-9089-9df6f71bae24",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-29",
        "lastDate": "2027-02-19",
        "dueDate": "2027-01-28",
        "seatKeptUntil": "2027-02-04",
        "status": "CANCELLED",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_LATE` | it is not due yet, or not needed any more | This payment is not late |
| 409 | `SEAT_STILL_KEPT` | `seatKeptUntil` has not passed | The seat is still kept for this student. You can free it later |
| 409 | `BOOKING_CLOSED` | it has ended | This booking is closed |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-refunds"></a>

### List what I have to give back

`GET /api/me/teacher/refunds`

Needs `MY_EARNINGS_READ`. Also what I gave back. The latest first. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `status` | query | `TO_REFUND` \| `REFUNDED` \| `NOT_RECEIVED` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/refunds?status=TO_REFUND
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [RefundResponse](#refundresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c984-b459-7656-8888-ee5683087984",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "sessions": 5,
        "amount": 900,
        "status": "TO_REFUND",
        "method": null,
        "createdAt": "2026-12-31T00:34:07.065438Z",
        "refundedAt": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 1,
    "totalPages": 1
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_PAGE",
  "message": "The page must be 0 or more, and the page size between 1 and 100",
  "data": null,
  "errors": {}
}
```

<a id="t-refunded"></a>

### Mark a refund as paid back

`POST /api/me/teacher/refunds/{id}/refunded`

Needs `MY_EARNINGS_UPDATE`. The parent can then say that it did not arrive.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `method` | `CASH` \| `TRANSFER` | yes |  |

```http
POST /api/me/teacher/refunds/01a2c984-b459-7656-8888-ee5683087984/refunded
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "method": "CASH"
}
```

#### Response

Status 200: `data` is [RefundResponse](#refundresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c984-b459-7656-8888-ee5683087984",
    "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
    "teacher": {
      "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
      "fullName": "Hala Mostafa"
    },
    "parent": {
      "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
      "fullName": "Hossam Badr"
    },
    "student": {
      "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
      "fullName": "Lina Badr"
    },
    "sessions": 5,
    "amount": 900,
    "status": "REFUNDED",
    "method": "CASH",
    "createdAt": "2026-12-31T00:34:07.065438Z",
    "refundedAt": "2026-12-31T00:34:07.098881Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `REFUND_NOT_FOUND` | no such refund of this teacher | Refund not found |
| 409 | `REFUND_DONE` | it is marked already | This refund is already marked as paid back |

For example, status 404:

```json
{
  "success": false,
  "code": "REFUND_NOT_FOUND",
  "message": "Refund not found",
  "data": null,
  "errors": {}
}
```

## Shapes of the answers

### Page

| Field | Type | Notes |
|---|---|---|
| `items` | list | in order |
| `page` | number | starts at 0 |
| `size` | number | up to 100 |
| `totalItems` | number | |
| `totalPages` | number | there is more while `page + 1 < totalPages` |

### AuthResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `user` | [UserResponse](#userresponse) | no |  |
| `tokens` | [TokenResponse](#tokenresponse) | no |  |

### MobileAuthResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `user` | [MobileUserResponse](#mobileuserresponse) | no |  |
| `tokens` | [TokenResponse](#tokenresponse) | no |  |

### ResetTokenResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `resetToken` | text | no |  |
| `expiresInSeconds` | number | no |  |

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |

### CenterOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
| `address` | text | yes |  |
| `lat` | number | yes |  |
| `lng` | number | yes |  |
| `active` | true or false | no |  |
| `media` | list of [CenterMediaResponse](#centermediaresponse) | no |  |

### UserResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `firstName` | text | no |  |
| `lastName` | text | no |  |
| `fullName` | text | no |  |
| `email` | text | yes |  |
| `emailVerified` | true or false | no |  |
| `phone` | text | yes |  |
| `phoneVerified` | true or false | no |  |
| `hasPassword` | true or false | no |  |
| `invited` | true or false | no | True while the account exists only because a teacher added a student with this phone number. It has no name until its owner signs up |
| `status` | `ACTIVE` \| `PENDING_APPROVAL` \| `SUSPENDED` | no | a new teacher is `PENDING_APPROVAL` |
| `roles` | list of `SUPER_ADMIN` \| `ADMIN` \| `CENTER` \| `TEACHER` \| `USER` | no |  |
| `permissions` | list of text | no |  |
| `relation` | `MOTHER` \| `FATHER` \| `GUARDIAN` | yes | Only for users with children |
| `grade` | text | yes | The code of the grade a user studies in. Null if they do not study |
| `subjects` | list of text | no | Only for teachers |
| `teachingPlaces` | list of `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only for teachers |
| `managedCenterId` | UUID | yes | Only for center accounts: the center they sign in for |
| `reviewRequestedAt` | time in UTC | yes | null: not sent for review, or the documents changed since |
| `rejectionReason` | text | yes | why an admin sent it back |
| `passwordChangedAt` | time in UTC | yes |  |
| `createdAt` | time in UTC | yes |  |

### DeviceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | text | no |  |
| `name` | text | yes |  |
| `platform` | `ANDROID` \| `IOS` | yes | Null unless the sign-in was at `POST /api/auth/login/mobile` |
| `osVersion` | text | yes |  |
| `appVersion` | text | yes |  |
| `signedInAt` | time in UTC | yes |  |
| `lastUsedAt` | time in UTC | no |  |
| `current` | true or false | no | this device |

### TeacherProfileResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `about` | text | yes |  |
| `yearsOfExperience` | number | yes |  |
| `takingNewStudents` | true or false | no |  |
| `grades` | list of text | no |  |
| `subjects` | list of text | no |  |

### PlacesAndPricesResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `places` | list of [PlaceResponse](#placeresponse) | no |  |
| `prices` | list of [PriceResponse](#priceresponse) | no |  |

### TeacherFileResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `PHOTO` \| `ID_FRONT` \| `ID_BACK` \| `CERTIFICATE` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |
| `checkedAt` | time in UTC | yes | When an admin checked it. Null while it waits |

### SeasonResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | the center it belongs to; null for one of a teacher |
| `startDate` | date `2028-09-16` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `status` | `OPEN` \| `SAVED` | no | `SAVED` after its last day: read only |
| `groupCount` | number | no |  |
| `studentCount` | number | no |  |

### SeasonDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `season` | [SeasonResponse](#seasonresponse) | no |  |
| `groups` | list of [GroupResponse](#groupresponse) | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |
| `groupProgress` | list of [GroupProgressResponse](#groupprogressresponse) | no | in the same order as `groups` |

### SeasonStudentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes | null when they have not said what they study |
| `group` | [GroupOption](#groupoption) | yes | their group in this season, or null |

### SeasonSlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `group` | [GroupOption](#groupoption) | yes | null while the slot is free |

### GroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `seasonId` | UUID | no |  |
| `teacher` | [GroupTeacher](#groupteacher) | no |  |
| `name` | text | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | only for `CENTER` |
| `seats` | number | no |  |
| `studentCount` | number | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `price` | [PriceResponse](#priceresponse) | yes | null when no price is set for this grade and place |

### GroupDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `group` | [GroupResponse](#groupresponse) | no |  |
| `students` | list of [GroupStudentResponse](#groupstudentresponse) | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |
| `studentProgress` | list of [StudentProgressResponse](#studentprogressresponse) | no | in the same order as `students` |

### NewStudentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `student` | [GroupStudentResponse](#groupstudentresponse) | no |  |
| `invitationSent` | true or false | no | whether the parent gets a WhatsApp message |
| `group` | [GroupResponse](#groupresponse) | no |  |

### GroupStudentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes |  |
| `paysFor` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `paidInCash` | true or false | no |  |
| `pricePerSession` | number | yes |  |

### TodaySessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `group` | [GroupOption](#groupoption) | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes |  |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `studentCount` | number | no |  |
| `session` | [SessionResponse](#sessionresponse) | yes | Null until the teacher starts it |

### SessionDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `session` | [SessionResponse](#sessionresponse) | no |  |
| `students` | list of [SessionStudentResponse](#sessionstudentresponse) | no |  |

### SessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `seasonId` | UUID | no |  |
| `group` | [GroupOption](#groupoption) | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes |  |
| `date` | date `2028-09-16` | no |  |
| `startTime` | text | no | when it was planned, in Egypt |
| `minutes` | number | no |  |
| `status` | `RUNNING` \| `ENDED` | no |  |
| `startedAt` | time in UTC | no |  |
| `endedAt` | time in UTC | yes |  |
| `studentCount` | number | no |  |
| `presentCount` | number | no |  |
| `lateCount` | number | no |  |
| `absentCount` | number | no |  |
| `quizTitle` | text | yes |  |
| `quizAverage` | number | yes | Out of 10, with one decimal. Null without marks |
| `greatCount` | number | no |  |
| `goodCount` | number | no |  |
| `needsCareCount` | number | no |  |
| `topic` | text | yes | What the lesson covered. Null until the report is written |
| `homework` | text | yes |  |
| `homeworkDue` | date `2028-09-16` | yes |  |
| `reportSentAt` | time in UTC | yes | When the parents first got the report. Null until then |

### AttendanceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `presentCount` | number | no |  |
| `lateCount` | number | no |  |
| `absentCount` | number | no |  |
| `quizAverage` | number | yes | Out of 10, with one decimal. Null without marks |
| `greatCount` | number | no |  |
| `goodCount` | number | no |  |
| `needsCareCount` | number | no |  |
| `sessions` | [PageResponseStudentSessionResponse](#pageresponsestudentsessionresponse) | no |  |

### TeacherPlanResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `limitsOn` | true or false | no |  |
| `plan` | [PlanResponse](#planresponse) | no |  |
| `period` | `MONTH` \| `SEASON` | yes |  |
| `startDate` | date `2028-09-16` | yes |  |
| `endDate` | date `2028-09-16` | yes |  |
| `price` | number | yes |  |
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes |  |
| `renews` | true or false | no |  |
| `studentCount` | number | no |  |
| `studentsLeft` | number | yes |  |
| `canOpenOldSeasons` | true or false | no |  |
| `mustChooseGroups` | true or false | no |  |
| `canChooseGroups` | true or false | no |  |
| `ended` | [EndedPlanResponse](#endedplanresponse) | yes |  |
| `groups` | list of [PlanGroupResponse](#plangroupresponse) | no |  |

### PlanChoiceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `maxStudents` | number | yes |  |
| `monthlyPrice` | number | no |  |
| `seasonPrice` | number | no |  |
| `seasonSaving` | number | yes |  |
| `monthlyDue` | number | no |  |
| `seasonDue` | number | no |  |
| `bigger` | true or false | no |  |
| `monthProduct` | text | yes |  |
| `seasonProduct` | text | yes |  |

### BuyingResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `stores` | list of `GOOGLE_PLAY` \| `APP_STORE` | no | Where plans can be bought now. Empty means that only an admin can give one |
| `accountToken` | UUID | no | Give this to the store when buying: as `obfuscatedAccountId` to Google Play, and as `appAccountToken` to the App Store. The purchase is then known as this teacher's, also when the app closes too early |

### ConfirmedPurchaseResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `status` | `WAITING` \| `PAID` \| `ENDED` \| `REFUNDED` \| `FAILED` | no | `WAITING`: the store has no money yet, and the plan starts by itself when it comes. `FAILED`: it never came |
| `started` | true or false | no | Whether it gave the teacher a plan |
| `needsReview` | true or false | no | It was paid, but the plan could not be started, for example without a season. An admin looks at it |
| `plan` | [TeacherPlanResponse](#teacherplanresponse) | no |  |

### PlanPaymentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes | Null when it was paid to an admin in cash |
| `plan` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `period` | `MONTH` \| `SEASON` | no |  |
| `amount` | number | yes | What the store took. Null when it does not tell |
| `currency` | text | yes | Such as `EGP` |
| `paidAt` | time in UTC | no |  |
| `orderId` | text | yes | The number of the order at the store. Null for cash |
| `refundedAt` | time in UTC | yes |  |

### BookingResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `status` | text | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no | Who asked and pays. The same person as the student when that is a `USER` |
| `student` | [BookingStudent](#bookingstudent) | no |  |
| `group` | [GroupOption](#groupoption) | yes | Null while the teacher has not chosen one |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no | Of the group, or those that were asked for |
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `sessions` | number | no |  |
| `price` | number | no | Of one session |
| `total` | number | no |  |
| `asked` | [AskedFor](#askedfor) | yes | Only when the teacher offered something else |
| `address` | text | yes | The teacher's home or another place. Parents get it after the first payment, and it is null until then |
| `note` | text | yes |  |
| `createdAt` | time in UTC | no |  |
| `answerBy` | time in UTC | no | Until when the teacher can answer while it is `WAITING`, or the parent while it is `OFFERED` |
| `closedAt` | time in UTC | yes |  |
| `declineReason` | `FULL` \| `TOO_FAR` \| `OTHER_GRADE` \| `NO_NEW_STUDENTS` \| `OTHER` | yes |  |
| `message` | text | yes |  |
| `suggestedGroup` | [BookableGroup](#bookablegroup) | yes | What the teacher suggested when declining |
| `firstDate` | date `2028-09-16` | yes | Of the lessons. Null until it is accepted |
| `lastDate` | date `2028-09-16` | yes |  |
| `paid` | number | no |  |
| `notPaid` | number | no | What is still to be paid, also later |
| `late` | true or false | no | The next payment is late |
| `payWith` | `CASH` \| `ONLINE` | no |  |
| `payBy` | time in UTC | yes | Until when the first payment must be made, or the seat is free again. Only for `ONLINE` while it is `ACCEPTED` |

### BookingDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `booking` | [BookingResponse](#bookingresponse) | no |  |
| `payments` | list of [PaymentResponse](#paymentresponse) | no |  |
| `refunds` | list of [RefundResponse](#refundresponse) | no |  |
| `unusedSessions` | number | no | Paid sessions that the student missed and that no payment can be reduced for. They are refunded when the student leaves the group |

### PaymentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `bookingId` | UUID | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no |  |
| `student` | [PersonOption](#personoption) | no |  |
| `group` | [GroupOption](#groupoption) | yes |  |
| `number` | number | no | Its place among the payments of the booking, from 1 |
| `sessions` | number | no |  |
| `missed` | number | no | Sessions missed before, which are taken off |
| `price` | number | no |  |
| `amount` | number | no |  |
| `firstDate` | date `2028-09-16` | no | Of the lessons it is for |
| `lastDate` | date `2028-09-16` | no |  |
| `dueDate` | date `2028-09-16` | no |  |
| `seatKeptUntil` | date `2028-09-16` | no | After it the teacher can free the seat |
| `status` | `DUE` \| `LATE` \| `PAID` \| `NO_CHARGE` \| `CANCELLED` | no |  |
| `method` | `CASH` \| `ONLINE` | no |  |
| `paidAt` | time in UTC | yes |  |
| `markedBy` | [PersonOption](#personoption) | yes | Who said that the money arrived. Null when it was paid online |
| `online` | [PaidOnline](#paidonline) | yes | Only when it was paid online |

### MoneyResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `received` | number | no | Between `from` and `to`, or ever |
| `notPaid` | number | no | Due today or before |
| `upcoming` | number | no | Due later |
| `toRefund` | number | no | Not refunded yet, or the parent says it did not arrive |
| `refunded` | number | no | Between `from` and `to`, or ever. It is not taken off `received` |

### WaysToPayResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `cash` | true or false | no | At least one of these two is true |
| `online` | true or false | no | Whether parents can pay online now. It needs a checked account, and a payment company that is switched on |
| `wantsOnline` | true or false | no | Whether the teacher wants online payments |
| `account` | [PayoutAccountResponse](#payoutaccountresponse) | yes | Null until one was sent |

### OnlinePaymentRow

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `payment` | [OnlinePaymentResponse](#onlinepaymentresponse) | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no |  |
| `student` | [PersonOption](#personoption) | no |  |
| `gateway` | `PAYMOB` | yes |  |

### RefundResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `bookingId` | UUID | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no |  |
| `student` | [PersonOption](#personoption) | no |  |
| `sessions` | number | no |  |
| `amount` | number | no |  |
| `status` | `TO_REFUND` \| `REFUNDED` \| `NOT_RECEIVED` | no |  |
| `method` | `CASH` \| `TRANSFER` | yes |  |
| `createdAt` | time in UTC | no |  |
| `refundedAt` | time in UTC | yes |  |

### TokenResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `accessToken` | text | no |  |
| `refreshToken` | text | no |  |
| `expiresInSeconds` | number | no |  |
| `tokenType` | text | no |  |

### MobileUserResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `firstName` | text | no |  |
| `lastName` | text | no |  |
| `fullName` | text | no |  |
| `email` | text | yes |  |
| `phone` | text | yes |  |
| `hasPassword` | true or false | no |  |
| `status` | `ACTIVE` \| `PENDING_APPROVAL` \| `SUSPENDED` | no |  |
| `roles` | list of `SUPER_ADMIN` \| `ADMIN` \| `CENTER` \| `TEACHER` \| `USER` | no |  |
| `relation` | `MOTHER` \| `FATHER` \| `GUARDIAN` | yes | Only for users with children |
| `grade` | text | yes | The code of the grade a user studies in. Null if they do not study |
| `subjects` | list of text | no | Only for teachers |
| `teachingPlaces` | list of `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only for teachers |
| `reviewRequestedAt` | time in UTC | yes | When a teacher sent their photo and ID to be checked. A pending teacher without it is not ready for review |
| `rejectionReason` | text | yes | What a teacher must fix before sending their photo and ID again. Null unless an admin turned them down |

### CenterMediaResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `IMAGE` \| `VIDEO` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |

### PlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `centers` | list of [CenterOption](#centeroption) | no |  |
| `address` | text | yes |  |
| `maxDistanceKm` | number | yes |  |
| `lat` | number | yes |  |
| `lng` | number | yes |  |

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### ProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `sessionCount` | number | no | those that have ended |
| `attendancePercent` | number | yes | came, also late; null while nobody was expected |

### GroupProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `groupId` | UUID | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### GroupTeacher

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

### SlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |

### StudentProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `attendedCount` | number | no | in this season, also late |
| `sessionCount` | number | no | how many they were expected in |
| `quizAverage` | number | yes | out of 10; null without marks |

### SessionStudentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `attendance` | `PRESENT` \| `LATE` \| `ABSENT` | yes | Null until the teacher takes attendance |
| `note` | text | yes |  |
| `mark` | number | yes | Of the quiz, 0 to 10 |
| `behavior` | `GREAT` \| `GOOD` \| `NEEDS_CARE` | yes |  |
| `parentNote` | text | yes | The note to the parent in the report |
| `paysFor` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `pricePerSession` | number | yes |  |

### PageResponseStudentSessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `items` | list of [StudentSessionResponse](#studentsessionresponse) | no |  |
| `page` | number | no |  |
| `size` | number | no |  |
| `totalItems` | number | no |  |
| `totalPages` | number | no |  |

### PlanResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `maxStudents` | number | yes |  |
| `monthlyPrice` | number | no |  |
| `seasonPrice` | number | no |  |

### EndedPlanResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `plan` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `period` | `MONTH` \| `SEASON` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `renewUntil` | date `2028-09-16` | no |  |

### PlanGroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
| `studentCount` | number | no |  |
| `status` | `OPEN` \| `FINISHING` \| `READ_ONLY` | no |  |
| `kept` | true or false | no |  |
| `paidUntil` | date `2028-09-16` | yes |  |

### PersonOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

### BookingStudent

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes |  |

### AskedFor

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `sessions` | number | no |  |
| `price` | number | no |  |
| `total` | number | no |  |

### BookableGroup

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `seatsLeft` | number | no |  |
| `endDate` | date `2028-09-16` | no | Of its season |

### PaidOnline

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `cardEnding` | text | yes |  |
| `receiptNumber` | text | yes |  |

### PayoutAccountResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `WALLET` \| `BANK` | no |  |
| `ending` | text | no | The last four digits. The whole number is never sent back to the app |
| `holderName` | text | no |  |
| `status` | `CHECKING` \| `CHECKED` \| `REJECTED` | no |  |
| `rejectReason` | text | yes |  |
| `sentAt` | time in UTC | no |  |
| `checkedAt` | time in UTC | yes |  |

### OnlinePaymentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `paymentId` | UUID | no |  |
| `bookingId` | UUID | no |  |
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `amount` | number | no |  |
| `status` | `PENDING` \| `PAID` \| `FAILED` \| `EXPIRED` | no | Only `PAID` when the payment company has said so. The page it sends the browser to at the end proves nothing |
| `checkoutUrl` | text | yes | The page to pay on, while it is `PENDING` |
| `expiresAt` | time in UTC | no |  |
| `paidAt` | time in UTC | yes |  |
| `cardEnding` | text | yes | The last four digits of the card |
| `receiptNumber` | text | yes | The number of the payment company, to show as the receipt number |
| `needsReview` | true or false | no | It was paid too late or twice. The money goes back to the parent |

### StudentSessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `seasonId` | UUID | no |  |
| `teacher` | [TeacherOption](#teacheroption) | no |  |
| `group` | [GroupOption](#groupoption) | no |  |
| `date` | date `2028-09-16` | no |  |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `status` | `RUNNING` \| `ENDED` | no |  |
| `attendance` | `PRESENT` \| `LATE` \| `ABSENT` | yes | Null until the teacher takes attendance |
| `note` | text | yes | only teachers, centers and admins get it; null for parents |
| `mark` | number | yes | For students and parents, this and the fields below are null until the report is sent. 0 to 10 |
| `behavior` | `GREAT` \| `GOOD` \| `NEEDS_CARE` | yes |  |
| `topic` | text | yes |  |
| `homework` | text | yes |  |
| `homeworkDue` | date `2028-09-16` | yes |  |
| `parentNote` | text | yes | The teacher's note about this student |
| `reportSentAt` | time in UTC | yes |  |

### TeacherOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `subjects` | list of text | no |  |

<a id="missing"></a>

## What is missing

Screens of the design that this backend cannot serve yet. No paths are proposed here, because their rules have to be decided first.

### Teacher app

| Design | Screen | What the backend needs |
|---|---|---|
| 1.3 | Terms and privacy | The text of the terms. The app only links to the privacy policy |
| 3.1 | Notifications | A list of notifications, and push messages. Nobody is told about a new request, an answer or a payment yet |
| 3.4, 3.7 | Undo an answer | Undoing after accepting or declining. Answering requests works |
| 4.6 | Ratings and comments | Ratings with replies |
| 5.4 | Slots of the season | Turning one off for new bookings. The slots, their groups and free seats work |
| 5.5, 5.6 | Days off | Days off, and what happens to their lessons |
| 6.7 | Student record | Comments of the parent. Payments, attendance, marks and behavior work |
| 6.8 | Messages | Messages between teacher and parent |
| 7.3 to 7.5 | Move to a place with another price | The price difference, and the parent's approval. A student with a booking can only move to a group with the same grade, place and number of lessons a week |
| 6.3, 8.1, 8.6 | Payment for each session | Who paid, inside the session itself. A booking has payments for one or more sessions |
| 9.3 to 9.6 | Move or cancel a session | A change to one planned session of a weekly slot |
| 10.4, 10.5 | Reminders | Reminding parents to pay |
| 16.1, 16.4 | Online money | The fee of the payment company, and which money is on the way. The rest works |
| 15.14 | Plan ends soon | A message 7 days before the end |
| 11.1 | Delete my account | Deleting one's own account. The app stores require it |
| 11.7 | Report a problem | Sending a problem to support. The app opens phone and WhatsApp instead |
| 13.6 | Copy more students than the plan holds | Leaving out a group. Adding too many is refused with `PLAN_FULL` |
| 13.3, 13.5 | Invite parents, who is joining | Invitations to the next season, with answers and a last day |
| 14.1, 14.2 | Season history | The money of one season, and which sessions are in which term. The rest works |

### Parent app

The parent app has not been moved to this backend, so this compares only the design with the endpoints that exist.

| Design | Screens | Backend today |
|---|---|---|
| 1.1 to 1.4 | Create an account | Ready: `POST /api/auth/codes`, `POST /api/auth/register/user`. The text of the terms is missing |
| 1.5 to 1.7 | Add your child | Ready: `POST /api/me/children`, `GET /api/grades/options` |
| 2.1 to 2.6 | Log in and reset password | Ready: the same calls as the teacher app |
| 3.1 to 3.4, 3.6, 3.7 | Find a teacher | Ready: `GET /api/teachers`, `GET /api/teachers/{id}`. Missing: ratings |
| 3.5 | Ratings and comments | Missing |
| 4.1 to 4.15 | Book and pay | Ready: `/api/me/bookings`, `POST /api/me/payments/{id}/online`. Missing: undoing a cancelled request, and the first day that the parent chooses |
| 5.1, 5.3, 5.6, 5.7 | Follow the child | Missing: notifications, comments and messages. The payments (5.3) are ready: `GET /api/me/payments` |
| 5.2, 5.4, 5.5 | Child progress, session report | Ready: `GET /api/me/children/{id}/attendance`, except whether it is paid |
| 6.1 | Children's timetable | Can be built: `GET /api/me/children/{id}/study-groups` has the lesson times, and `GET /api/me/children/{id}/attendance` who came |
| 6.2, 6.3 | Tell about an absence | Missing |
| 7.1, 7.2 | Approve a move | Missing |
| 7.3, 7.4 | Refund from the teacher | Ready: `GET /api/me/refunds`, `PUT /api/me/refunds/{id}` |
| 8.1, 8.2 | Rate the teacher | Missing |
| 9.1, 9.2, 9.6 to 9.8 | Payments and receipts | Ready: `GET /api/me/payments`, `GET /api/me/payments/totals`, `GET /api/me/refunds` |
| 9.3 | Can’t take new payments | Partly: starting an online payment is refused with `PAYMENT_WAY_OFF` |
| 9.4, 9.5 | A session that did not happen | Missing |
| 10.1, 10.2 | Account and details | Ready: `GET` and `PATCH /api/me`. The number changes as in the teacher app. Notification choices are missing |
| 10.3 to 10.5 | Edit or remove a child | Ready: `PATCH` and `DELETE /api/me/children/{id}` |
| 10.6 | Saved teachers | Missing. `GET /api/me/memberships` gives the teachers they learn with |
| 10.7 to 10.10 | Password, devices, language | Ready: the same calls as the teacher app |
| 10.11, 10.12 | Help, report a problem | Missing: sending a problem |
| 10.13 | Delete account | Missing. The app stores require it |
| 11.1 to 11.3 | New school year | Can be built: one `PATCH /api/me/children/{id}` for each child |
| 11.4, 11.5 | Keep the seat | Missing |
| 11.6 | Past years | Partly: `study-groups` and `attendance` include seasons that have ended. The payments are in `GET /api/me/payments` |
