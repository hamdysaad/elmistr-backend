# Parent app: endpoint contract

What this backend already offers to the parent app, and what each call sends and gets back.

**Host (dev server):** `https://elmistr.158.101.238.166.sslip.io`. To try the endpoints: [Swagger](https://elmistr.158.101.238.166.sslip.io/swagger-ui/index.html).

- **Screens** below lists the calls of each screen, with the screen numbers of `Elmistr-app-screens.pdf`.
- **[Endpoints](#endpoints)** has the full request, the full response and the errors of each call.
- **[What is missing](#missing)** lists the screens of the design that have no endpoint yet, such as finding a teacher, booking and paying.

The parent app does not use this backend yet, so when a screen calls what is a suggestion.

The fields come from the OpenAPI document of the backend, and the requests and responses are real calls with test data. The error examples are put together from the codes and texts of the backend. In examples, lists show at most two items, and tokens and passwords are replaced.

> This describes the code of 30 December 2026. **[screens](screens/README.md#parent-app)** has the same details as one file for each screen. The teacher app: [teacher-app-endpoints.md](teacher-app-endpoints.md).

## Seasons and sessions

- A **season** is a period with a first and a last day, such as a school year, with the groups of a teacher or a center. `SAVED` means that it has ended.
- A **session** is one lesson of a group. The teacher starts it, takes attendance and ends it. Parents can only look. They see the marks, behavior and report once the teacher has sent the report, and never the teacher's own notes on the attendance.

> **Changed on 30 December 2026.** In `study-groups`, `session` and `sessionId` are now `season` and `seasonId`.

## Rules for every call

| | |
|---|---|
| Address | `https://elmistr.158.101.238.166.sslip.io` (dev). There is no production address yet. |
| Body | JSON |
| `Authorization` | `Bearer <accessToken>` on every call that is not public |
| `Accept-Language` | `ar` or `en`. Changes `message`, and the names of grades and subjects |
| Dates | `2028-09-16`. Lesson times are Egypt time, and other times are UTC |
| Ids | UUIDs, sent as text. Treat them as unknown text: do not count with them or read a time from them |
| Phone numbers | `01012345678` or with the country code. Answers have the country code |
| One-time codes | By WhatsApp, SMS or email, as an admin has set it. Only codes to log in or reset a password can go by email. A server with `OTP_FIXED_CODE=000000` (development only) sends nothing, and every code is `000000`. A code must still be asked for first, at most once a minute. Admins cannot use it |

**Base response.** Every answer has the same five fields.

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
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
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

**Signing in.** The access token lasts 15 minutes and the refresh token 30 days. When a call answers 401, the app should [renew the tokens](#refresh) once and send the call again. When the renewal is refused, it should sign out. When it cannot reach the server, it should stay signed in.

<a id="any-error"></a>

**Errors any call can give**, which the endpoints below do not repeat:

| Status | Code | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | a field is missing or not valid |
| 400 | `MALFORMED_REQUEST`, `INVALID_PARAMETER` | the body or a parameter cannot be read |
| 401 | `AUTHENTICATION_REQUIRED`, `INVALID_ACCESS_TOKEN` | no token, or an old one |
| 403 | `ACCESS_DENIED` | the account does not have the permission |
| 500 | `INTERNAL_ERROR` | a fault in the server |

A user has every permission named below by default. An admin can change that.

## Screens

### Starting and signing up

#### Start of the app

| When | Calls |
|---|---|
| The phone was signed in before | [`GET /api/me`](#me) |
| Then, and after signing in | [`GET /api/me/children`](#children)<br>[`GET /api/grades/options`](#grades) |

`GET /api/me` also has the `permissions` of the account.

#### Create an account (1.1 to 1.4)

| When | Calls |
|---|---|
| Send code, with `purpose` `SIGN_UP` | [`POST /api/auth/codes`](#send-code) |
| The code is complete | [`POST /api/auth/register/user`](#register) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/auth/codes`](#send-code) |

The text of the terms has no endpoint yet.

#### Add your child (1.5 to 1.7)

| When | Calls |
|---|---|
| Opens | [`GET /api/grades/options`](#grades) |
| Save the child | [`POST /api/me/children`](#child-new) |

Offer only grades with `active` true.

#### Log in (2.1 to 2.6)

| When | Calls |
|---|---|
| Log in | [`POST /api/auth/login/mobile`](#login) |
| Log in with a code, with `purpose` `LOGIN` | [`POST /api/auth/codes`](#send-code) |
| The login code is complete | [`POST /api/auth/login-with-code`](#login-code) |

#### Reset password (2.1 to 2.6)

| When | Calls |
|---|---|
| Send code | [`POST /api/auth/forgot-password`](#forgot) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/auth/forgot-password`](#forgot) |
| The code is complete | [`POST /api/auth/verify-reset-code`](#verify) |
| Save password | [`POST /api/auth/reset-password`](#reset) |

Then they log in again: every sign-in has ended.

### Children

#### Child progress and session report (5.2, 5.4, 5.5)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/children`](#children)<br>[`GET /api/me/children/{id}/study-groups`](#child-groups) |
| For each teacher, with `teacherId` | [`GET /api/me/children/{id}/attendance`](#child-attendance) |

The marks, behavior, topic, homework and note of a session are null until the teacher has sent its report. The answer has everything that the session report (5.5) shows, except the payment and the comment.

#### Children's timetable (6.1)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/children`](#children) |
| For each child: the lesson times, and who came | [`GET /api/me/children/{id}/study-groups`](#child-groups)<br>[`GET /api/me/children/{id}/attendance`](#child-attendance) |

The lesson times are the `slots` of each group whose season is `OPEN`.

#### A child's teachers and centers

| When | Calls |
|---|---|
| Opens | [`GET /api/me/children/{id}/memberships`](#child-teachers) |

Not a screen of the design. The nearest is Saved teachers (10.6), which has no endpoint yet.

#### Edit or remove a child (10.3 to 10.5)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/children`](#children)<br>[`GET /api/grades/options`](#grades) |
| Save | [`PATCH /api/me/children/{id}`](#child-save) |
| Remove | [`DELETE /api/me/children/{id}`](#child-delete) |
| Reads one child again | [`GET /api/me/children/{id}`](#child) |

#### New school year (11.1 to 11.3)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/children`](#children)<br>[`GET /api/grades/options`](#grades) |
| Save, once for each child | [`PATCH /api/me/children/{id}`](#child-save) |

There is no single call for all children. Keeping the seat (11.4, 11.5) has no endpoint yet.

#### Past years (11.6)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/children`](#children) |
| For each child | [`GET /api/me/children/{id}/study-groups`](#child-groups)<br>[`GET /api/me/children/{id}/attendance`](#child-attendance) |

Seasons with `status` `SAVED` have ended. Money has no endpoint yet.

### A user who studies

#### My own studies

| When | Calls |
|---|---|
| Save my grade | [`PATCH /api/me`](#me-save) |
| My groups and lesson times | [`GET /api/me/study-groups`](#my-groups) |
| My attendance | [`GET /api/me/attendance`](#my-attendance) |
| My teachers and centers | [`GET /api/me/memberships`](#my-teachers) |

Not a screen of the design. For a user who is a student themselves and not a parent. An empty `grade` means that they do not study.

### My account

#### Account and details (10.1, 10.2)

| When | Calls |
|---|---|
| Opens | [`GET /api/me`](#me) |
| Save the details | [`PATCH /api/me`](#me-save) |
| New number: send code | [`POST /api/me/phone/code`](#phone-code) |
| The code is complete | [`PUT /api/me/phone`](#phone) |
| Log out | [`POST /api/auth/logout`](#logout) |

Notification choices have no endpoint yet. Forget the tokens even when logging out fails.

#### Password, devices and language (10.7 to 10.10)

| When | Calls |
|---|---|
| Save password | [`PUT /api/me/password`](#password) |
| Opens the devices | [`GET /api/me/devices`](#devices) |
| Log out a device | [`DELETE /api/me/devices/{id}`](#device-out)<br>[`GET /api/me/devices`](#devices) |
| Choose a language: the names again, with the new `Accept-Language` | [`GET /api/grades/options`](#grades) |

## Endpoints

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

### Create a user account

`POST /api/auth/register/user`

Public, no token. Needs a `SIGN_UP` code. The user is signed in, with `status` `ACTIVE`. When a teacher has already added children with this number, they are in the account.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | yes | up to 75 characters |
| `lastName` | text | yes | up to 75 characters |
| `phone` | text | yes | up to 30 characters |
| `code` | text | yes | up to 20 characters |
| `password` | text | yes | at least 8 characters with a number |
| `acceptTerms` | true or false | yes |  |
| `deviceName` | text | no | up to 100 characters |

```http
POST /api/auth/register/user
Accept-Language: en
Content-Type: application/json

{
  "firstName": "Salma",
  "lastName": "Adel",
  "phone": "+201090000002",
  "code": "612177",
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
      "id": "01a2c88e-2898-7b26-b688-02c34485268e",
      "firstName": "Salma",
      "lastName": "Adel",
      "fullName": "Salma Adel",
      "email": null,
      "emailVerified": false,
      "phone": "+201090000002",
      "phoneVerified": true,
      "hasPassword": true,
      "invited": false,
      "status": "ACTIVE",
      "roles": [
        "USER"
      ],
      "permissions": [
        "MY_CHILDREN_READ",
        "MY_CHILDREN_CREATE"
      ],
      "relation": null,
      "grade": null,
      "subjects": [],
      "teachingPlaces": [],
      "managedCenterId": null,
      "reviewRequestedAt": null,
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T20:04:49.431793Z",
      "createdAt": "2026-12-30T20:04:49.432734Z"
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

<a id="login"></a>

### Sign in to the teacher or parent app

`POST /api/auth/login/mobile`

Public, no token. `role` says which app it is: `TEACHER` for the teacher app, `USER` for the parent app. An account without that role is refused with `WRONG_APP`. The user has only what the apps need. `device` is shown in `GET /api/me/devices`. A teacher with status `PENDING_APPROVAL` can sign in. `GET /api/me` has the rest of the account, such as its `permissions`.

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
  "identifier": "parent1@example.com",
  "password": "secret-2027",
  "role": "USER",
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
      "id": "01a2c88e-1fcf-7d0a-ac3a-43619936e4ad",
      "firstName": "Nadia",
      "lastName": "Kamel",
      "fullName": "Nadia Kamel",
      "email": "parent1@example.com",
      "phone": "+447700900108",
      "hasPassword": true,
      "status": "ACTIVE",
      "roles": [
        "USER"
      ],
      "relation": "MOTHER",
      "grade": null,
      "subjects": [],
      "teachingPlaces": [],
      "reviewRequestedAt": null,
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

Public, no token. Needs a `LOGIN` code. This call does not check which app it is: refuse an account whose `roles` has no `USER`, and log it out again. The answer has the whole account, more than the login with a password.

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
  "phone": "+447700900108",
  "code": "316069",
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
      "id": "01a2c88e-1fcf-7d0a-ac3a-43619936e4ad",
      "firstName": "Nadia",
      "lastName": "Kamel",
      "fullName": "Nadia Kamel",
      "email": "parent1@example.com",
      "emailVerified": false,
      "phone": "+447700900108",
      "phoneVerified": true,
      "hasPassword": true,
      "invited": false,
      "status": "ACTIVE",
      "roles": [
        "USER"
      ],
      "permissions": [
        "MY_CHILDREN_READ",
        "MY_CHILDREN_CREATE"
      ],
      "relation": "MOTHER",
      "grade": null,
      "subjects": [],
      "teachingPlaces": [],
      "managedCenterId": null,
      "reviewRequestedAt": null,
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T20:04:47.182043Z",
      "createdAt": "2026-12-30T20:04:47.183827Z"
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
    "id": "01a2c88e-1fcf-7d0a-ac3a-43619936e4ad",
    "firstName": "Nadia",
    "lastName": "Kamel",
    "fullName": "Nadia Kamel",
    "email": "parent1@example.com",
    "emailVerified": false,
    "phone": "+447700900108",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "USER"
    ],
    "permissions": [
      "MY_CHILDREN_READ",
      "MY_CHILDREN_CREATE"
    ],
    "relation": "MOTHER",
    "grade": null,
    "subjects": [],
    "teachingPlaces": [],
    "managedCenterId": null,
    "reviewRequestedAt": null,
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:47.182043Z",
    "createdAt": "2026-12-30T20:04:47.183827Z"
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="me-save"></a>

### Update my details

`PATCH /api/me`

Any signed-in account. Fields left out are not changed, and an empty `email` removes it. `relation` and `grade` are only for users: `grade` is for one who studies, and an empty one removes it. Only admins may send `phone`: everyone else confirms a new number with a code, at `PUT /api/me/phone`.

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
  "firstName": "Nadia",
  "lastName": "Kamel",
  "relation": "MOTHER"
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
    "id": "01a2c88e-1fcf-7d0a-ac3a-43619936e4ad",
    "firstName": "Nadia",
    "lastName": "Kamel",
    "fullName": "Nadia Kamel",
    "email": "parent1@example.com",
    "emailVerified": false,
    "phone": "+447700900108",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "USER"
    ],
    "permissions": [
      "MY_CHILDREN_READ",
      "MY_CHILDREN_CREATE"
    ],
    "relation": "MOTHER",
    "grade": null,
    "subjects": [],
    "teachingPlaces": [],
    "managedCenterId": null,
    "reviewRequestedAt": null,
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:47.182043Z",
    "createdAt": "2026-12-30T20:04:47.183827Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 403 | `ACCESS_DENIED` | it has a `phone` | You do not have permission to do this |
| 400 | `INVALID_GRADE` | unknown or not active | Choose a grade from the list |
| 409 | `EMAIL_IN_USE` | another account has it | This email is already in use |
| 400 | `IDENTIFIER_REQUIRED` | removes the email of an account without a phone number | An email or a phone number is required |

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
  "phone": "+201090000008",
  "code": "405933"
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
    "id": "01a2c88e-1fcf-7d0a-ac3a-43619936e4ad",
    "firstName": "Nadia",
    "lastName": "Kamel",
    "fullName": "Nadia Kamel",
    "email": "parent1@example.com",
    "emailVerified": false,
    "phone": "+201090000008",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "USER"
    ],
    "permissions": [
      "MY_CHILDREN_READ",
      "MY_CHILDREN_CREATE"
    ],
    "relation": "MOTHER",
    "grade": null,
    "subjects": [],
    "teachingPlaces": [],
    "managedCenterId": null,
    "reviewRequestedAt": null,
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:47.182043Z",
    "createdAt": "2026-12-30T20:04:47.183827Z"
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

<a id="children"></a>

### List my children, one page at a time

`GET /api/me/children`

Needs `MY_CHILDREN_READ`. `page` starts at 0 and `size` is at most 100. `sort` is a field name, optionally followed by `,asc` or `,desc`, such as `createdAt,desc`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `grade` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |
| `sort` | query | text | no |  |

```http
GET /api/me/children?page=0&size=100
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6",
        "firstName": "Ziad",
        "lastName": "Hassan",
        "grade": "PREP_3",
        "schoolType": "LANGUAGES",
        "school": "Nile Language School"
      },
      {
        "id": "01a2c88e-1fd3-71a5-ab6a-7a3833e5de97",
        "firstName": "Malak",
        "lastName": "Hassan",
        "grade": "PRIMARY_5",
        "schoolType": "LANGUAGES",
        "school": "Nile Language School"
      }
    ],
    "page": 0,
    "size": 100,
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
| 400 | `INVALID_SORT` | a field that cannot be sorted by | This list cannot be sorted that way |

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

<a id="child-new"></a>

### Add a child

`POST /api/me/children`

Needs `MY_CHILDREN_CREATE`.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | yes | up to 75 characters |
| `lastName` | text | yes | up to 75 characters |
| `grade` | text | yes |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | yes |  |
| `school` | text | no | up to 150 characters |

```http
POST /api/me/children
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "firstName": "Omar",
  "lastName": "Adel",
  "grade": "PREP_1",
  "schoolType": "LANGUAGES",
  "school": "Nile Language School"
}
```

#### Response

Status 201: `data` is [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-28a2-7d26-a1d6-836a71e36454",
    "firstName": "Omar",
    "lastName": "Adel",
    "grade": "PREP_1",
    "schoolType": "LANGUAGES",
    "school": "Nile Language School"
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

<a id="child-groups"></a>

### List the groups my child is in

`GET /api/me/children/{id}/study-groups`

Needs `MY_MEMBERSHIPS_READ`. With the teacher, season, lesson times and price of each. The latest first, also in seasons that have ended.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/children/01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6/study-groups
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [StudyGroupResponse](#studygroupresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "teacher": {
        "id": "01a2c88e-2127-7ef1-a819-7f684de69de3",
        "fullName": "Nour Samir",
        "subjects": [
          "ENGLISH",
          "MATH"
        ]
      },
      "season": {
        "id": "01a2c88e-22e4-7acc-b8db-c9c79c11d57e",
        "startDate": "2026-10-30",
        "endDate": "2027-06-30",
        "status": "OPEN"
      },
      "group": {
        "id": "01a2c88e-22eb-71be-934f-fe7df27cca6a",
        "seasonId": "01a2c88e-22e4-7acc-b8db-c9c79c11d57e",
        "teacher": {
          "id": "01a2c88e-2127-7ef1-a819-7f684de69de3",
          "fullName": "Nour Samir"
        },
        "name": "Nile Prep 3 Maths",
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "seats": 20,
        "studentCount": 1,
        "slots": [
          {
            "id": "01a2c88e-22eb-72bc-bb6c-20f6acebe00d",
            "day": "SUNDAY",
            "date": null,
            "startTime": "12:00",
            "minutes": 90
          },
          {
            "id": "01a2c88e-22eb-732f-bca0-434b5efa6487",
            "day": "WEDNESDAY",
            "date": null,
            "startTime": "12:00",
            "minutes": 90
          }
        ],
        "price": {
          "grade": "PREP_3",
          "place": "CENTER",
          "oneSession": 160,
          "severalSessions": 150,
          "term": 140,
          "fullYear": 130
        }
      },
      "paysFor": "ONE_SESSION",
      "paidInCash": false,
      "pricePerSession": 160
    },
    {
      "teacher": {
        "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
        "fullName": "Hala Mostafa",
        "subjects": [
          "MATH",
          "PHYSICS"
        ]
      },
      "season": {
        "id": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "startDate": "2026-09-30",
        "endDate": "2027-05-30",
        "status": "OPEN"
      },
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
      "paysFor": "TERM",
      "paidInCash": true,
      "pricePerSession": 200
    }
  ],
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="child-attendance"></a>

### Get the attendance of my child

`GET /api/me/children/{id}/attendance`

Needs `MY_MEMBERSHIPS_READ`. The sessions with all teachers, the latest first, with the totals. With `teacherId`, only those with that teacher. The marks, behavior and report of a session show once the teacher has sent its report.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `teacherId` | query | UUID | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/children/01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6/attendance?page=0&size=20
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
    "presentCount": 6,
    "lateCount": 1,
    "absentCount": 3,
    "quizAverage": 7.9,
    "greatCount": 5,
    "goodCount": 2,
    "needsCareCount": 0,
    "sessions": {
      "items": [
        {
          "id": "01a2c88e-2311-7578-b53f-0170d4b6bb0d",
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
            "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
            "name": "Prep 3 A"
          },
          "date": "2026-12-29",
          "startTime": "17:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "PRESENT",
          "note": null,
          "mark": 7,
          "behavior": "GREAT",
          "topic": "Revision of the last lesson",
          "homework": "Workbook, the next two pages",
          "homeworkDue": "2027-01-05",
          "parentNote": null,
          "reportSentAt": "2026-12-29T16:30:00Z"
        },
        {
          "id": "01a2c88e-232f-7ba1-82df-b8f201591ed0",
          "seasonId": "01a2c88e-228d-742d-86c1-30951416fcd5",
          "teacher": {
            "id": "01a2c88e-2127-7ef1-a819-7f684de69de3",
            "fullName": "Nour Samir",
            "subjects": [
              "ENGLISH",
              "MATH"
            ]
          },
          "group": {
            "id": "01a2c88e-2292-7445-94ef-9e5615377eb5",
            "name": "Prep 3 Maths"
          },
          "date": "2026-12-28",
          "startTime": "18:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "PRESENT",
          "note": null,
          "mark": 9,
          "behavior": "GREAT",
          "topic": "Revision of the last lesson",
          "homework": "Workbook, the next two pages",
          "homeworkDue": "2027-01-04",
          "parentNote": "Worked well today. Please practice the steps at home.",
          "reportSentAt": "2026-12-28T17:30:00Z"
        }
      ],
      "page": 0,
      "size": 20,
      "totalItems": 10,
      "totalPages": 1
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="child-teachers"></a>

### List the teachers and centers my child learns with

`GET /api/me/children/{id}/memberships`

Needs `MY_MEMBERSHIPS_READ`. A photo or video of a center opens with `GET /api/centers/{id}/media/{mediaId}` and the access token: `id` is of the center, and `mediaId` is the `id` in `media`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/children/01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6/memberships
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [MembershipsResponse](#membershipsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "teachers": [
      {
        "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
        "fullName": "Hala Mostafa",
        "subjects": [
          "MATH",
          "PHYSICS"
        ]
      },
      {
        "id": "01a2c88e-2127-7ef1-a819-7f684de69de3",
        "fullName": "Nour Samir",
        "subjects": [
          "ENGLISH",
          "MATH"
        ]
      }
    ],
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
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="child-save"></a>

### Update a child

`PATCH /api/me/children/{id}`

Needs `MY_CHILDREN_UPDATE`. Fields left out are not changed. An empty `school` removes it.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | no | up to 75 characters |
| `lastName` | text | no | up to 75 characters |
| `grade` | text | no |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | no |  |
| `school` | text | no | up to 150 characters |

```http
PATCH /api/me/children/01a2c88e-28a2-7d26-a1d6-836a71e36454
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "grade": "PREP_2"
}
```

#### Response

Status 200: `data` is [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-28a2-7d26-a1d6-836a71e36454",
    "firstName": "Omar",
    "lastName": "Adel",
    "grade": "PREP_2",
    "schoolType": "LANGUAGES",
    "school": "Nile Language School"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 400 | `INVALID_GRADE` | unknown or not active | Choose a grade from the list |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="child-delete"></a>

### Remove a child

`DELETE /api/me/children/{id}`

Needs `MY_CHILDREN_DELETE`. The child also leaves their groups. An admin can restore the child.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/children/01a2c88e-28a2-7d26-a1d6-836a71e36454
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
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="child"></a>

### Get one child

`GET /api/me/children/{id}`

Needs `MY_CHILDREN_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/children/01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6",
    "firstName": "Ziad",
    "lastName": "Hassan",
    "grade": "PREP_3",
    "schoolType": "LANGUAGES",
    "school": "Nile Language School"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="my-groups"></a>

### List the groups I am in

`GET /api/me/study-groups`

Needs `MY_MEMBERSHIPS_READ`. With the teacher, season, lesson times and price of each. The latest first, also in seasons that have ended. For a user who studies, with a `grade` of their own.

#### Request

```http
GET /api/me/study-groups
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [StudyGroupResponse](#studygroupresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "teacher": {
        "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
        "fullName": "Dina Rashad",
        "subjects": [
          "ENGLISH",
          "FRENCH"
        ]
      },
      "season": {
        "id": "01a2c88e-227f-706a-a30e-aedea81cf301",
        "startDate": "2026-11-30",
        "endDate": "2027-07-30",
        "status": "OPEN"
      },
      "group": {
        "id": "01a2c88e-2282-7e20-a7f2-7ce37cfc9cb6",
        "seasonId": "01a2c88e-227f-706a-a30e-aedea81cf301",
        "teacher": {
          "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
          "fullName": "Dina Rashad"
        },
        "name": "Secondary 3 English",
        "grade": "SEC_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "seats": 20,
        "studentCount": 2,
        "slots": [
          {
            "id": "01a2c88e-2281-7381-ab1c-0f7ef4925242",
            "day": "FRIDAY",
            "date": null,
            "startTime": "18:00",
            "minutes": 120
          }
        ],
        "price": {
          "grade": "SEC_3",
          "place": "CENTER",
          "oneSession": 290,
          "severalSessions": 280,
          "term": 270,
          "fullYear": 260
        }
      },
      "paysFor": "ONE_SESSION",
      "paidInCash": false,
      "pricePerSession": 290
    },
    {
      "teacher": {
        "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
        "fullName": "Dina Rashad",
        "subjects": [
          "ENGLISH",
          "FRENCH"
        ]
      },
      "season": {
        "id": "01a2c88e-22e4-7acc-b8db-c9c79c11d57e",
        "startDate": "2026-10-30",
        "endDate": "2027-06-30",
        "status": "OPEN"
      },
      "group": {
        "id": "01a2c88e-22f4-79a5-9332-7dab915b2ee1",
        "seasonId": "01a2c88e-22e4-7acc-b8db-c9c79c11d57e",
        "teacher": {
          "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
          "fullName": "Dina Rashad"
        },
        "name": "Nile Secondary 3 Speaking",
        "grade": "SEC_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "seats": 20,
        "studentCount": 2,
        "slots": [
          {
            "id": "01a2c88e-22f4-7a83-ab22-b45d887453d4",
            "day": "TUESDAY",
            "date": null,
            "startTime": "12:00",
            "minutes": 90
          }
        ],
        "price": {
          "grade": "SEC_3",
          "place": "CENTER",
          "oneSession": 290,
          "severalSessions": 280,
          "term": 270,
          "fullYear": 260
        }
      },
      "paysFor": "ONE_SESSION",
      "paidInCash": false,
      "pricePerSession": 290
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="my-attendance"></a>

### Get my attendance

`GET /api/me/attendance`

Needs `MY_MEMBERSHIPS_READ`. For a user who studies: the sessions with all teachers, the latest first, with the totals. With `teacherId`, only those with that teacher. The marks, behavior and report of a session show once the teacher has sent its report.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `teacherId` | query | UUID | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/attendance?page=0&size=20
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
    "presentCount": 2,
    "lateCount": 1,
    "absentCount": 1,
    "quizAverage": 7.0,
    "greatCount": 2,
    "goodCount": 1,
    "needsCareCount": 0,
    "sessions": {
      "items": [
        {
          "id": "01a2c88e-2323-72ed-a0f7-dcb7dfbf7957",
          "seasonId": "01a2c88e-22e4-7acc-b8db-c9c79c11d57e",
          "teacher": {
            "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
            "fullName": "Dina Rashad",
            "subjects": [
              "ENGLISH",
              "FRENCH"
            ]
          },
          "group": {
            "id": "01a2c88e-22f4-79a5-9332-7dab915b2ee1",
            "name": "Nile Secondary 3 Speaking"
          },
          "date": "2026-12-29",
          "startTime": "12:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "ABSENT",
          "note": null,
          "mark": null,
          "behavior": null,
          "topic": "Revision of the last lesson",
          "homework": "Workbook, the next two pages",
          "homeworkDue": "2027-01-05",
          "parentNote": null,
          "reportSentAt": "2026-12-29T11:30:00Z"
        },
        {
          "id": "01a2c88e-2320-7dce-9e81-28661bc8779d",
          "seasonId": "01a2c88e-227f-706a-a30e-aedea81cf301",
          "teacher": {
            "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
            "fullName": "Dina Rashad",
            "subjects": [
              "ENGLISH",
              "FRENCH"
            ]
          },
          "group": {
            "id": "01a2c88e-2282-7e20-a7f2-7ce37cfc9cb6",
            "name": "Secondary 3 English"
          },
          "date": "2026-12-25",
          "startTime": "18:00",
          "minutes": 120,
          "status": "ENDED",
          "attendance": "PRESENT",
          "note": null,
          "mark": 5,
          "behavior": "GOOD",
          "topic": "Revision of the last lesson",
          "homework": "Workbook, the next two pages",
          "homeworkDue": "2027-01-01",
          "parentNote": null,
          "reportSentAt": "2026-12-25T18:00:00Z"
        }
      ],
      "page": 0,
      "size": 20,
      "totalItems": 4,
      "totalPages": 1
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

<a id="my-teachers"></a>

### List the teachers and centers I learn with

`GET /api/me/memberships`

Needs `MY_MEMBERSHIPS_READ`. Only the user's own, not those of the children. A photo or video of a center opens with `GET /api/centers/{id}/media/{mediaId}` and the access token: `id` is of the center, and `mediaId` is the `id` in `media`.

#### Request

```http
GET /api/me/memberships
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [MembershipsResponse](#membershipsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "teachers": [
      {
        "id": "01a2c88e-1d40-7112-893c-cbd62cb1ceca",
        "fullName": "Dina Rashad",
        "subjects": [
          "ENGLISH",
          "FRENCH"
        ]
      },
      {
        "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
        "fullName": "Hala Mostafa",
        "subjects": [
          "MATH",
          "PHYSICS"
        ]
      }
    ],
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
      }
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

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

### ChildResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `firstName` | text | no |  |
| `lastName` | text | no |  |
| `grade` | text | no |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | yes |  |
| `school` | text | yes |  |

### StudyGroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `teacher` | [TeacherOption](#teacheroption) | no |  |
| `season` | [SeasonOption](#seasonoption) | no |  |
| `group` | [GroupResponse](#groupresponse) | no |  |
| `paysFor` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `paidInCash` | true or false | no |  |
| `pricePerSession` | number | yes |  |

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

### MembershipsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `teachers` | list of [TeacherOption](#teacheroption) | no |  |
| `centers` | list of [CenterOption](#centeroption) | no |  |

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

### TeacherOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `subjects` | list of text | no |  |

### SeasonOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `startDate` | date `2028-09-16` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `status` | `OPEN` \| `SAVED` | no |  |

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

### PageResponseStudentSessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `items` | list of [StudentSessionResponse](#studentsessionresponse) | no |  |
| `page` | number | no |  |
| `size` | number | no |  |
| `totalItems` | number | no |  |
| `totalPages` | number | no |  |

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

### GroupTeacher

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### SlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |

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

### CenterMediaResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `IMAGE` \| `VIDEO` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

<a id="missing"></a>

## What is missing

Screens of the design that this backend cannot serve yet, or only in part. No paths are proposed here, because the rules for money and bookings have to be decided first.

| Design | Screens | Backend today |
|---|---|---|
| 1.1 to 1.4 | Create an account | Ready: `POST /api/auth/codes`, `POST /api/auth/register/user`. The text of the terms is missing |
| 3.1 to 3.6 | Find a teacher | Missing: search by place, subject and price, the public profile, and ratings |
| 4.1 to 4.8 | Book and pay | Missing: bookings and payments |
| 5.1, 5.3, 5.6, 5.7 | Follow the child | Missing: notifications, payments, comments and messages |
| 6.1 | Children's timetable | Can be built: `GET /api/me/children/{id}/study-groups` has the lesson times, and `GET /api/me/children/{id}/attendance` who came |
| 6.2, 6.3 | Tell about an absence | Missing |
| 7.1 to 7.4 | Move and refund | Missing |
| 8.1, 8.2 | Rate the teacher | Missing |
| 9.1, 9.2 | Payments and receipts | Missing |
| 10.1, 10.2 | Account and details | Ready: `GET` and `PATCH /api/me`. A new number needs a code: `PUT /api/me/phone`. Notification choices are missing |
| 10.6 | Saved teachers | Missing. `GET /api/me/memberships` gives the teachers they learn with |
| 10.11, 10.12 | Help, report a problem | Missing: sending a problem |
| 10.13 | Delete account | Missing. The app stores require it |
| 11.4, 11.5 | Keep the seat | Missing |
| 11.6 | Past years | Partly: `study-groups` and `attendance` include seasons that have ended. Money is missing |

Signing in with Google, Apple or Facebook (`POST /api/auth/social`, and `POST /api/me/social-accounts` to link an account) is built but off until an admin of the server configures it.
