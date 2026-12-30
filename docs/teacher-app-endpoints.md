# Teacher app: endpoint contract

What each screen of the new teacher app (`TeacherAssistantApp/lib/elmistr`) sends to this backend, and what comes back.

**Host (dev server):** `https://elmistr.158.101.238.166.sslip.io`. To try the endpoints: [Swagger](https://elmistr.158.101.238.166.sslip.io/swagger-ui/index.html).

- **Screens** below lists the calls of each screen, with the screen numbers of `Elmistr-app-screens.pdf`.
- **[Endpoints](#endpoints)** has the full request, the full response and the errors of each call.
- **[What is missing](#missing)** lists the screens of the design that have no endpoint yet, for the teacher app and the parent app.

The fields come from the OpenAPI document of the backend, and the requests and responses are real calls with test data. The error examples are put together from the codes and texts of the backend. In examples, lists show at most two items, and tokens and passwords are replaced.

> This describes the code of 30 December 2026. **[screens](screens/README.md)** has the same details as one file for each screen, also for the parent app. The parent app: [parent-app-endpoints.md](parent-app-endpoints.md).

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

Steps 6 to 8 can be in any order. Ending needs the attendance of every student. After the end, attendance, marks, behavior and the report can still be corrected until the season ends. Payment has no endpoint yet.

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

The app as built works out the lessons on the phone from the `slots` of the groups in open seasons. `GET /api/me/teacher/sessions/today` now has them, with the ones of centers and whether each was started. The unpaid amount has no endpoint yet.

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

Not built in the app yet, so when it calls what is a suggestion. Work out what is done from the answer: attendance when no student has a null `attendance`, quiz when `quizAverage` is there, and the report when `reportSentAt` is there. Payment (8.6) has no endpoint yet. Moving or cancelling a planned session has none either: `DELETE` is only for one started by mistake.

#### Requests (3.2)

No calls: it says "Not available yet". See [what is missing](#missing).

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

Read only when its season is `SAVED`. `progress` has the attendance of the group and `studentProgress` that of each student. The app works out the planned sessions from the `slots`. The list of sessions is not built in the app yet. The unpaid amount has no endpoint yet.

#### Student in a group (6.7)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |
| Changes how they pay, or paid in cash | [`PATCH /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-save) |
| Remove | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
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

The request replaces everything: a place or price left out is deleted. The app sends all four prices of a grade and place, or none.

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

Public, no token. Each refresh token works once. Using one again ends all of the user's sessions. Save both new tokens. Send one refresh at a time: using a token twice ends every sign-in of the user.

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
          },
          {
            "id": "01a2c88e-20c2-77a1-931a-2d7d13e014d5",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2c88e-20d7-7d43-876e-f86b5a3da064",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22145,
                "uploadedAt": "2026-12-30T20:04:47.447760Z"
              },
              {
                "id": "01a2c88e-20eb-7e5e-afb9-aea3a5acc947",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22673,
                "uploadedAt": "2026-12-30T20:04:47.467824Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10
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

Needs `MY_TEACHING_UPDATE`. Send the whole screen: a place or price left out is removed, and so are the prices of a removed place. Prices are whole EGP for one session, one row for each grade and place, only for grades in the teacher profile. Works while the account is under review.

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
        "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "01a2c88e-20c2-77a1-931a-2d7d13e014d5"
      ]
    },
    {
      "place": "STUDENT_HOME",
      "maxDistanceKm": 10
    }
  ],
  "prices": [
    {
      "grade": "PREP_1",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
    },
    {
      "grade": "PREP_2",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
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
          },
          {
            "id": "01a2c88e-20c2-77a1-931a-2d7d13e014d5",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2c88e-20d7-7d43-876e-f86b5a3da064",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22145,
                "uploadedAt": "2026-12-30T20:04:47.447760Z"
              },
              {
                "id": "01a2c88e-20eb-7e5e-afb9-aea3a5acc947",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22673,
                "uploadedAt": "2026-12-30T20:04:47.467824Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10
      }
    ],
    "prices": [
      {
        "grade": "PREP_1",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
      },
      {
        "grade": "PREP_2",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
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

Needs `MY_SEASONS_UPDATE`. For a student who joined the teacher outside the app. The parent is invited on WhatsApp, and sees the student after signing up with this number. If the number already has a student with this name, that student is added. Only for approved teachers.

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
| 409 | `STUDENT_OTHER_GRADE` | a student with this name studies in another grade | A group can only have students of its own grade |
| 409 | `GROUP_FULL` | no seat left | There are not enough seats in this group |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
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

Needs `MY_SEASONS_UPDATE`. They stay a student of the teacher.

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

Screens of the design that this backend cannot serve yet. No paths are proposed here, because the rules for money and bookings have to be decided first.

### Teacher app

| Design | Screen | What the backend needs |
|---|---|---|
| 1.3 | Terms and privacy | The text of the terms. The app only links to the privacy policy |
| 3.1 | Notifications | A list of notifications, and push messages |
| 3.2 to 3.7 | Booking requests | Requests from parents: list, detail, accept, decline with a reason, undo |
| 4.6 | Ratings and comments | Ratings with replies |
| 5.4 | Slots of the season | Turning one off for new bookings. The slots, their groups and free seats work |
| 5.5, 5.6 | Days off | Days off, and what happens to their lessons |
| 6.7 | Student record | Payments and comments of the parent. Attendance, marks, behavior and how they pay work |
| 6.8 | Messages | Messages between teacher and parent |
| 7.3, 7.4 | Move to a dearer place | The price difference and the parent's approval. The move itself works |
| 7.5 to 7.9 | Refunds | The amount to refund, and marking it paid. Removing a student works |
| 6.3, 8.1, 8.6, 9.1 | Payment | Who paid for each session, and what is due. The rest of a session works |
| 9.3 to 9.6 | Move or cancel a session | A change to one planned session of a weekly slot |
| 10.1 to 10.3 | Earnings | Money received, not paid and to refund |
| 11.1 | Delete my account | Deleting one's own account. The app stores require it |
| 11.7 | Report a problem | Sending a problem to support. The app opens phone and WhatsApp instead |
| 13.3, 13.5 | Invite parents, who is joining | Invitations to the next season, with answers and a last day |
| 14.1, 14.2 | Season history | The money, and which sessions are in which term. The rest works |

### Parent app

The parent app has not been moved to this backend, so this compares only the design with the endpoints that exist.

| Design | Screens | Backend today |
|---|---|---|
| 1.1 to 1.4 | Create an account | Ready: `POST /api/auth/codes`, `POST /api/auth/register/user`. The text of the terms is missing |
| 1.5 to 1.7 | Add your child | Ready: `POST /api/me/children`, `GET /api/grades/options` |
| 2.1 to 2.6 | Log in and reset password | Ready: the same calls as the teacher app |
| 3.1 to 3.6 | Find a teacher | Missing: search by place, subject and price, the public profile, and ratings |
| 4.1 to 4.8 | Book and pay | Missing: bookings and payments |
| 5.1, 5.3, 5.6, 5.7 | Follow the child | Missing: notifications, payments, comments and messages |
| 5.2, 5.4, 5.5 | Child progress, session report | Ready: `GET /api/me/children/{id}/attendance`, except whether it is paid |
| 6.1 | Children's timetable | Can be built: `GET /api/me/children/{id}/study-groups` has the lesson times, and `GET /api/me/children/{id}/attendance` who came |
| 6.2, 6.3 | Tell about an absence | Missing |
| 7.1 to 7.4 | Move and refund | Missing |
| 8.1, 8.2 | Rate the teacher | Missing |
| 9.1, 9.2 | Payments and receipts | Missing |
| 10.1, 10.2 | Account and details | Ready: `GET` and `PATCH /api/me`. The number changes as in the teacher app. Notification choices are missing |
| 10.3 to 10.5 | Edit or remove a child | Ready: `PATCH` and `DELETE /api/me/children/{id}` |
| 10.6 | Saved teachers | Missing. `GET /api/me/memberships` gives the teachers they learn with |
| 10.7 to 10.10 | Password, devices, language | Ready: the same calls as the teacher app |
| 10.11, 10.12 | Help, report a problem | Missing: sending a problem |
| 10.13 | Delete account | Missing. The app stores require it |
| 11.1 to 11.3 | New school year | Can be built: one `PATCH /api/me/children/{id}` for each child |
| 11.4, 11.5 | Keep the seat | Missing |
| 11.6 | Past years | Partly: `study-groups` and `attendance` include seasons that have ended. Money is missing |
