# Teacher app: endpoint contract

What each screen of the new teacher app (`TeacherAssistantApp/lib/elmistr`) sends to this backend, and what comes back.

**Host (dev server):** `https://elmistr.158.101.238.166.sslip.io`. To try the endpoints: [Swagger](https://elmistr.158.101.238.166.sslip.io/swagger-ui/index.html).

- **Screens** below lists the calls of each screen, with the screen numbers of `Elmistr-app-screens.pdf`.
- **[Endpoints](#endpoints)** has the full request, the full response and the errors of each call.
- **[What is missing](#missing)** lists the screens of the design that have no endpoint yet, for the teacher app and the parent app.

The fields come from the OpenAPI document of the backend, and the requests and responses are real calls with test data. The error examples are put together from the codes and texts of the backend. In examples, lists show at most two items, and tokens and passwords are replaced.

> This describes the code of 30 December 2026. **[screens](screens/README.md)** has the same details as one file for each screen, also for the parent app. The parent app: [parent-app-endpoints.md](parent-app-endpoints.md).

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
    "password": "must be at least 8 characters with a number, and not too long",
    "firstName": "is required"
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
| After signing in, on every start: the shared data | [`GET /api/grades/options`](#grades)<br>[`GET /api/subjects/options`](#subjects)<br>[`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

The file is read for the photo only, and a session with its groups once for each one that is `OPEN`. The screens below that say "shared data" show these answers and send nothing when they open.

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

Shown while `reviewRequestedAt` is set. The teacher may open the app and prepare sessions, but cannot add new students yet.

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

#### Today (8.1)

| When | Calls |
|---|---|
| Opens | Shared data |
| Pull down | [`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session)<br>[`GET /api/me`](#me) |

Lessons are worked out on the phone from the `slots` of the groups in open sessions.

#### Requests (3.2)

No calls: it says "Not available yet". See [what is missing](#missing).

#### My week (9.1)

Shared data, no calls of its own.

### Groups and students

#### Groups (6.1)

| When | Calls |
|---|---|
| Opens | Shared data |
| Pull down | [`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

#### All students (6.2)

| When | Calls |
|---|---|
| Opens, types a name, or scrolls: `size` 50 | [`GET /api/me/teacher/sessions/{id}/students`](#students) |

#### Group (6.3, 6.4, 14.3)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |

Read only when its session is `SAVED`.

#### Student in a group (6.7)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |
| Changes how they pay, or paid in cash | [`PATCH /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-save) |
| Remove | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

#### Move a student (7.1, 7.2)

| When | Calls |
|---|---|
| Opens | Shared data |
| Move: reads who is in the new group, then saves them with the student added | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Undo, back to the group before | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save) |
| Undo, for one who had no group | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove) |

Saving a group replaces everyone in it, so always read it first.

#### New student (6.5, 6.6, 12.10 to 12.12)

| When | Calls |
|---|---|
| Add student | [`POST /api/me/teacher/groups/{id}/students`](#student-new)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

### Sessions

#### Sessions (12.1, 12.14)

Shared data, no calls of its own.

#### Session (12.4, 12.13, 14.1)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/teacher/sessions/{id}`](#session) |

#### New session, or change the dates (12.2, 12.3)

| When | Calls |
|---|---|
| Create session | [`POST /api/me/teacher/sessions`](#session-new)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Save changes | [`PATCH /api/me/teacher/sessions/{id}`](#session-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Delete this session | [`DELETE /api/me/teacher/sessions/{id}`](#session-delete)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

#### New group, or edit a group (12.5, 12.6)

| When | Calls |
|---|---|
| Opens | Shared data |
| Next: students | [`POST /api/me/teacher/sessions/{id}/groups`](#group-new)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Save changes | [`PATCH /api/me/teacher/groups/{id}`](#group-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Delete group | [`DELETE /api/me/teacher/groups/{id}`](#group-delete)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

The app sends every field when it saves, not only what changed.

#### Add a time (12.7, 12.8)

No calls: the time is saved with the group. The app finds a taken time by itself, and the server checks again (`SLOT_TAKEN`).

#### Choose students (12.9)

| When | Calls |
|---|---|
| Opens: the group, and every page of the students of its grade, `size` 100 | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`GET /api/me/teacher/sessions/{id}/students`](#students) |
| Save group | [`PUT /api/me/teacher/groups/{id}/students`](#students-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

#### Copy groups (13.1, 13.2, 13.4)

| When | Calls |
|---|---|
| Opens: the old session | [`GET /api/me/teacher/sessions/{id}`](#session) |
| Copy, for each group | [`POST /api/me/teacher/sessions/{id}/groups`](#group-new) |
| Copy with the same students, for each group | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`GET /api/me/teacher/sessions/{id}/students`](#students)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save) |
| After the last one | [`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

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
| Save changes | [`PUT /api/me/teacher/places-and-prices`](#places-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

The request replaces everything: a place or price left out is deleted. The app sends all four prices of a grade and place, or none.

#### Weekly times (5.4)

Shared data, no calls of its own.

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
  "code": "220480",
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
      "id": "01a2c44d-abff-7f81-b854-9f4f455f02f3",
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
      "passwordChangedAt": "2026-12-30T00:15:54.366844Z",
      "createdAt": "2026-12-30T00:15:54.367983Z"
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
      "id": "01a2c44d-a3e8-7506-9a03-f0f71a99ab09",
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
      "reviewRequestedAt": "2026-12-30T18:29:55.410207Z",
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
  "code": "566969",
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
      "id": "01a2c44d-a48b-7b53-acb7-6306ee3a2f67",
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
      "reviewRequestedAt": "2026-12-30T00:15:52.524310Z",
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T00:15:52.457473Z",
      "createdAt": "2026-12-30T00:15:52.459722Z"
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
      "id": "01a2c44d-a3e8-7506-9a03-f0f71a99ab09",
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
      "reviewRequestedAt": "2026-12-30T00:15:52.396857Z",
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T00:15:52.294389Z",
      "createdAt": "2026-12-30T00:15:52.296349Z"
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
  "code": "751930"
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
        "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "name": "Nile Learning Center",
        "address": "12 Tahrir Street, Dokki, Giza",
        "lat": 30.0385,
        "lng": 31.2118,
        "active": true,
        "media": [
          {
            "id": "01a2c44d-a375-72c4-9faa-33435ff903b8",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 22260,
            "uploadedAt": "2026-12-30T00:15:52.180880Z"
          },
          {
            "id": "01a2c44d-a3ac-7845-afd6-3de7f81ea70e",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 20579,
            "uploadedAt": "2026-12-30T00:15:52.236437Z"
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
    "id": "01a2c44d-a3e8-7506-9a03-f0f71a99ab09",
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
    "reviewRequestedAt": "2026-12-30T00:15:52.396857Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T00:15:52.294389Z",
    "createdAt": "2026-12-30T00:15:52.296349Z"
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
    "id": "01a2c44d-a3e8-7506-9a03-f0f71a99ab09",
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
    "reviewRequestedAt": "2026-12-30T00:15:52.396857Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T00:15:52.294389Z",
    "createdAt": "2026-12-30T00:15:52.296349Z"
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
  "code": "929242"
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
    "id": "01a2c44d-a3e8-7506-9a03-f0f71a99ab09",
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
    "reviewRequestedAt": "2026-12-30T00:15:52.396857Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T00:15:52.294389Z",
    "createdAt": "2026-12-30T00:15:52.296349Z"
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
      "id": "aaa68196-367a-4120-bf08-0c990421146b",
      "name": "iPhone 17",
      "platform": "IOS",
      "osVersion": "19.1",
      "appVersion": "1.4.0",
      "signedInAt": "2026-12-30T18:29:57.875882Z",
      "lastUsedAt": "2026-12-30T18:29:57.887388Z",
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
DELETE /api/me/devices/f468f929-6717-4723-b6d9-f68aeed973af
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
    "id": "01a2c44d-a3e8-7506-9a03-f0f71a99ab09",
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
    "reviewRequestedAt": "2026-12-30T00:15:52.396857Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T00:15:52.294389Z",
    "createdAt": "2026-12-30T00:15:52.296349Z"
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
            "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a375-72c4-9faa-33435ff903b8",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22260,
                "uploadedAt": "2026-12-30T00:15:52.180880Z"
              },
              {
                "id": "01a2c44d-a3ac-7845-afd6-3de7f81ea70e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20579,
                "uploadedAt": "2026-12-30T00:15:52.236437Z"
              }
            ]
          },
          {
            "id": "01a2c44d-a88c-724d-bbba-2454a76bfde9",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a89f-7ff7-a18a-973806e40f7d",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21688,
                "uploadedAt": "2026-12-30T00:15:53.503933Z"
              },
              {
                "id": "01a2c44d-a8b5-7e72-97b1-6f3237eff80f",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22555,
                "uploadedAt": "2026-12-30T00:15:53.525830Z"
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
        "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "01a2c44d-a88c-724d-bbba-2454a76bfde9"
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
            "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a375-72c4-9faa-33435ff903b8",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22260,
                "uploadedAt": "2026-12-30T00:15:52.180880Z"
              },
              {
                "id": "01a2c44d-a3ac-7845-afd6-3de7f81ea70e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20579,
                "uploadedAt": "2026-12-30T00:15:52.236437Z"
              }
            ]
          },
          {
            "id": "01a2c44d-a88c-724d-bbba-2454a76bfde9",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a89f-7ff7-a18a-973806e40f7d",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21688,
                "uploadedAt": "2026-12-30T00:15:53.503933Z"
              },
              {
                "id": "01a2c44d-a8b5-7e72-97b1-6f3237eff80f",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22555,
                "uploadedAt": "2026-12-30T00:15:53.525830Z"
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
      "id": "01a2c44d-ac34-72f5-a480-48b857944bc2",
      "kind": "PHOTO",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T00:15:54.420142Z",
      "checkedAt": null
    },
    {
      "id": "01a2c44d-ac3c-75d7-8b9e-084dd5ef76cc",
      "kind": "ID_FRONT",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T00:15:54.428326Z",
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
GET /api/me/teacher/files/01a2c44d-ac34-72f5-a480-48b857944bc2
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
    "id": "01a2c44d-ac34-72f5-a480-48b857944bc2",
    "kind": "PHOTO",
    "contentType": "image/jpeg",
    "sizeBytes": 663,
    "uploadedAt": "2026-12-30T00:15:54.420142Z",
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
DELETE /api/me/teacher/files/01a2c44d-ac42-76f9-bce7-a202d422b758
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
    "id": "01a2c44d-abff-7f81-b854-9f4f455f02f3",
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
    "reviewRequestedAt": "2026-12-30T00:15:54.458614Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T00:15:54.366844Z",
    "createdAt": "2026-12-30T00:15:54.367983Z"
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

<a id="sessions"></a>

### List my sessions

`GET /api/me/teacher/sessions`

Needs `MY_SESSIONS_READ`. The latest first.

#### Request

```http
GET /api/me/teacher/sessions
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [SessionResponse](#sessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    {
      "id": "01a2c44d-aa0e-705e-b94c-1eeefa5520e6",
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

<a id="session-new"></a>

### Create a session

`POST /api/me/teacher/sessions`

Needs `MY_SESSIONS_UPDATE`. Its dates cannot overlap another session.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `startDate` | date `2028-09-16` | yes |  |
| `endDate` | date `2028-09-16` | yes |  |

```http
POST /api/me/teacher/sessions
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "startDate": "2028-09-16",
  "endDate": "2029-06-30"
}
```

#### Response

Status 201: `data` is [SessionResponse](#sessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c44d-ae01-7112-b540-c0cb2328a3cb",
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
| 400 | `INVALID_SESSION_DATES` | the end is not after the start | The end date must be after the start date |
| 400 | `SESSION_IN_PAST` | it has ended already | The end date has already passed. Choose a later one |
| 409 | `SESSION_OVERLAP` | another session has some of these days | You already have a session on some of these dates |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_SESSION_DATES",
  "message": "The end date must be after the start date",
  "data": null,
  "errors": {}
}
```

<a id="session"></a>

### Get a session with its groups

`GET /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/sessions/01a2c44d-a9ec-7926-ae8d-5c7956200014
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
      "id": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    "groups": [
      {
        "id": "01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb",
        "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
        "name": "Prep 3 A",
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
          "name": "Nile Learning Center"
        },
        "seats": 12,
        "studentCount": 3,
        "slots": [
          {
            "day": "SATURDAY",
            "date": null,
            "startTime": "17:00",
            "minutes": 90
          },
          {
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
        "id": "01a2c44d-aa04-73ae-b892-240fdd923039",
        "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c44d-a88c-724d-bbba-2454a76bfde9",
          "name": "سنتر النور"
        },
        "seats": 10,
        "studentCount": 1,
        "slots": [
          {
            "day": "SUNDAY",
            "date": null,
            "startTime": "16:00",
            "minutes": 90
          },
          {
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

<a id="session-save"></a>

### Change the dates of a session

`PATCH /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_UPDATE`. Fields left out are not changed.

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
PATCH /api/me/teacher/sessions/01a2c44d-ae01-7112-b540-c0cb2328a3cb
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "startDate": "2028-09-16",
  "endDate": "2029-06-15"
}
```

#### Response

Status 200: `data` is [SessionResponse](#sessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c44d-ae01-7112-b540-c0cb2328a3cb",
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
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 400 | `INVALID_SESSION_DATES` | the end is not after the start | The end date must be after the start date |
| 400 | `SESSION_IN_PAST` | it would have ended | The end date has already passed. Choose a later one |
| 400 | `INVALID_SLOT` | a single lesson would be outside the dates | Choose either a day of the week or a date within the session, and a time that ends before midnight |
| 409 | `SESSION_OVERLAP` | another session has some of these days | You already have a session on some of these dates |
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

<a id="session-delete"></a>

### Delete a session without groups

`DELETE /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_UPDATE`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/sessions/01a2c44d-ae01-7112-b540-c0cb2328a3cb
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
| 409 | `SESSION_HAS_GROUPS` | delete its groups first | This session has groups, so it cannot be deleted. Delete them first |
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

<a id="students"></a>

### List my students with their group in a session

`GET /api/me/teacher/sessions/{id}/students`

Needs `MY_SESSIONS_READ` and `MY_STUDENTS_READ`. To choose who goes in a group, send its `grade`: students who have not said what they study are included. `inGroup` is true for only those in a group, and false for only those in none. `search` matches part of the name. In order of name.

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
GET /api/me/teacher/sessions/01a2c44d-a9ec-7926-ae8d-5c7956200014/students?grade=PREP_3&page=0&size=50
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [SessionStudentResponse](#sessionstudentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "kind": "CHILD",
        "id": "01a2c44d-aa00-7e00-9236-d5b75a1345c4",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3",
        "group": {
          "id": "01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb",
          "name": "Prep 3 A"
        }
      },
      {
        "kind": "CHILD",
        "id": "01a2c44d-aa43-7600-b87b-01f3532ec3d0",
        "fullName": "Laila Hazem",
        "grade": "PREP_3",
        "group": {
          "id": "01a2c44d-aa3f-72d9-98b7-e029ae85424b",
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
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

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

<a id="group-new"></a>

### Add a group to a session

`POST /api/me/teacher/sessions/{id}/groups`

Needs `MY_SESSIONS_UPDATE`. Its grade and place must be in the teacher's profile. Two groups cannot meet at the same time. `SLOT_TAKEN` names the group that already does.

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
| `slots` | list of `SlotRequest` | yes | at least one; at most 50 |

`SlotRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | for every week; send `day` or `date`, not both |
| `date` | date `2028-09-16` | no | for one lesson, inside the session |
| `startTime` | text | yes | `HH:mm`, Egypt time; must end by midnight |
| `minutes` | number | yes | 15 to 480 |

```http
POST /api/me/teacher/sessions/01a2c44d-a9ec-7926-ae8d-5c7956200014/groups
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "name": "Prep 3 B",
  "grade": "PREP_3",
  "place": "CENTER",
  "centerId": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
  "seats": 12,
  "slots": [
    {
      "day": "THURSDAY",
      "startTime": "08:00",
      "minutes": 60
    }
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
    "id": "01a2c44d-ade9-7ee9-b1c3-3337d9f00ec2",
    "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
    "name": "Prep 3 B",
    "grade": "PREP_3",
    "place": "CENTER",
    "center": {
      "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
      "name": "Nile Learning Center"
    },
    "seats": 12,
    "studentCount": 0,
    "slots": [
      {
        "day": "THURSDAY",
        "date": null,
        "startTime": "08:00",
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
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |
| 400 | `GRADE_NOT_TAUGHT` | not in the teacher profile | Add this grade to your profile before creating a group for it |
| 400 | `PLACE_NOT_TAUGHT` | not in places and prices | Add this place to your places and prices before creating a group there |
| 400 | `INVALID_CENTER` | not one of their centers, or none sent and they have several | Choose centers from the list |
| 400 | `INVALID_SLOT` | both or neither of `day` and `date`, outside the session, or past midnight | Choose either a day of the week or a date within the session, and a time that ends before midnight |
| 409 | `SLOT_TAKEN` | names the group that already meets then | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

<a id="group"></a>

### Get a group with its students

`GET /api/me/teacher/groups/{id}`

Needs `MY_SESSIONS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/groups/01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb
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
      "id": "01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb",
      "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "name": "Prep 3 A",
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "name": "Nile Learning Center"
      },
      "seats": 12,
      "studentCount": 3,
      "slots": [
        {
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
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
        "id": "01a2c44d-aa00-7e00-9236-d5b75a1345c4",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3",
        "paysFor": "FULL_YEAR",
        "paidInCash": true,
        "pricePerSession": 190
      },
      {
        "kind": "CHILD",
        "id": "01a2c44d-a9fb-7164-aed5-7f522164614f",
        "fullName": "Omar Sayed",
        "grade": "PREP_3",
        "paysFor": "ONE_SESSION",
        "paidInCash": false,
        "pricePerSession": 220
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

Needs `MY_SESSIONS_UPDATE`. Fields left out are not changed. When `slots` is sent, it replaces all of them.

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
| `slots` | list of `SlotRequest` | no | at least one; at most 50 |

`SlotRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | for every week; send `day` or `date`, not both |
| `date` | date `2028-09-16` | no | for one lesson, inside the session |
| `startTime` | text | yes | `HH:mm`, Egypt time; must end by midnight |
| `minutes` | number | yes | 15 to 480 |

```http
PATCH /api/me/teacher/groups/01a2c44d-ade9-7ee9-b1c3-3337d9f00ec2
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "name": "Prep 3 B",
  "grade": "PREP_3",
  "place": "CENTER",
  "centerId": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
  "seats": 10,
  "slots": [
    {
      "day": "THURSDAY",
      "startTime": "08:00",
      "minutes": 60
    }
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
    "id": "01a2c44d-ade9-7ee9-b1c3-3337d9f00ec2",
    "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
    "name": "Prep 3 B",
    "grade": "PREP_3",
    "place": "CENTER",
    "center": {
      "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
      "name": "Nile Learning Center"
    },
    "seats": 10,
    "studentCount": 0,
    "slots": [
      {
        "day": "THURSDAY",
        "date": null,
        "startTime": "08:00",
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
| 400 | `INVALID_SLOT` | both or neither of `day` and `date`, outside the session, or past midnight | Choose either a day of the week or a date within the session, and a time that ends before midnight |
| 409 | `SLOT_TAKEN` | names the group that already meets then | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `GROUP_FULL` | fewer seats than students | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | a student in it studies in another grade | A group can only have students of its own grade |
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

Needs `MY_SESSIONS_UPDATE`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/groups/01a2c44d-ade9-7ee9-b1c3-3337d9f00ec2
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
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

Needs `MY_SESSIONS_UPDATE`. Send everyone: a student left out leaves the group. Choose from `GET /api/me/teacher/sessions/{id}/students`. A student is in one group of a session, so someone from another group moves here and keeps how they pay.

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
PUT /api/me/teacher/groups/01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb/students
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c44d-aa00-7e00-9236-d5b75a1345c4"
    },
    {
      "kind": "CHILD",
      "id": "01a2c44d-a9fb-7164-aed5-7f522164614f"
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
      "id": "01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb",
      "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "name": "Prep 3 A",
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "name": "Nile Learning Center"
      },
      "seats": 12,
      "studentCount": 3,
      "slots": [
        {
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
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
        "id": "01a2c44d-aa00-7e00-9236-d5b75a1345c4",
        "fullName": "Habiba Nasser",
        "grade": "PREP_3",
        "paysFor": "FULL_YEAR",
        "paidInCash": true,
        "pricePerSession": 190
      },
      {
        "kind": "CHILD",
        "id": "01a2c44d-a9fb-7164-aed5-7f522164614f",
        "fullName": "Omar Sayed",
        "grade": "PREP_3",
        "paysFor": "ONE_SESSION",
        "paidInCash": false,
        "pricePerSession": 220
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
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

Needs `MY_SESSIONS_UPDATE`. For a student who joined the teacher outside the app. The parent is invited on WhatsApp, and sees the student after signing up with this number. If the number already has a student with this name, that student is added. Only for approved teachers.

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
POST /api/me/teacher/groups/01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb/students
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
      "id": "01a2c44d-add5-7aa3-8455-0543fc97f8ae",
      "fullName": "Yara Hisham",
      "grade": "PREP_3",
      "paysFor": "ONE_SESSION",
      "paidInCash": false,
      "pricePerSession": 220
    },
    "invitationSent": true,
    "group": {
      "id": "01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb",
      "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "name": "Prep 3 A",
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "name": "Nile Learning Center"
      },
      "seats": 12,
      "studentCount": 4,
      "slots": [
        {
          "day": "SATURDAY",
          "date": null,
          "startTime": "17:00",
          "minutes": 90
        },
        {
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
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

Needs `MY_SESSIONS_UPDATE`. Fields left out are not changed.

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
PATCH /api/me/teacher/groups/01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb/students/CHILD/01a2c44d-aa00-7e00-9236-d5b75a1345c4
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
    "id": "01a2c44d-aa00-7e00-9236-d5b75a1345c4",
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
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

Needs `MY_SESSIONS_UPDATE`. They stay a student of the teacher.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `kind` | path | `USER` \| `CHILD` | yes |  |
| `studentId` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/groups/01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb/students/CHILD/01a2c44d-aa00-7e00-9236-d5b75a1345c4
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
| 409 | `SESSION_ENDED` | its last day has passed | This session has ended, so it can only be read |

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

### SessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `startDate` | date `2028-09-16` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `status` | `OPEN` \| `SAVED` | no | `SAVED` after its last day: read only |
| `groupCount` | number | no |  |
| `studentCount` | number | no |  |

### SessionDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `session` | [SessionResponse](#sessionresponse) | no |  |
| `groups` | list of [GroupResponse](#groupresponse) | no |  |

### SessionStudentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes | null when they have not said what they study |
| `group` | [GroupOption](#groupoption) | yes | their group in this session, or null |

### GroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `sessionId` | UUID | no |  |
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
| `pricePerSession` | number | yes | from the price of the group and `paysFor`; null when the teacher has not set one |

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

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### SlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |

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
| 5.4 | Booking slots | The times show, but one cannot be closed to parents |
| 5.5, 5.6 | Days off | Days off, and what happens to their lessons |
| 6.7 | Student record | Attendance, marks and notes. How they pay works |
| 6.8 | Messages | Messages between teacher and parent |
| 7.3, 7.4 | Move to a dearer place | The price difference and the parent's approval. The move itself works |
| 7.5 to 7.9 | Refunds | The amount to refund, and marking it paid. Removing a student works |
| 8.2 to 8.7 | Teach a lesson | Attendance, quiz, behavior, payment and report for each lesson |
| 9.2 to 9.5 | Move or cancel a lesson | A change to one lesson of a weekly time |
| 10.1 to 10.3 | Earnings | Money received, not paid and to refund |
| 11.1 | Delete my account | Deleting one's own account. The app stores require it |
| 11.7 | Report a problem | Sending a problem to support. The app opens phone and WhatsApp instead |
| 13.3, 13.5 | Invite parents, who is joining | Invitations to the next session, with answers and a last day |
| 14.1, 14.2, 14.4 | Session history | Lessons, attendance and money of an old session. Its groups and students work |

### Parent app

The parent app has not been moved to this backend, so this compares only the design with the endpoints that exist.

| Design | Screens | Backend today |
|---|---|---|
| 1.1 to 1.4 | Create an account | Ready: `POST /api/auth/codes`, `POST /api/auth/register/user`. The text of the terms is missing |
| 1.5 to 1.7 | Add your child | Ready: `POST /api/me/children`, `GET /api/grades/options` |
| 2.1 to 2.6 | Log in and reset password | Ready: the same calls as the teacher app |
| 3.1 to 3.6 | Find a teacher | Missing: search by place, subject and price, the public profile, and ratings |
| 4.1 to 4.8 | Book and pay | Missing: bookings and payments |
| 5.1 to 5.7 | Follow the child | Missing: notifications, progress, lesson reports, comments and messages |
| 6.1 | Children's timetable | Can be built: `GET /api/me/children/{id}/study-groups` has the lesson times. Attendance is missing |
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
| 11.6 | Past years | Partly: `study-groups` includes sessions that have ended. Marks and money are missing |
