# Parent app: endpoint contract

What this backend already offers to the parent app, and what each call sends and gets back.

**Host (dev server):** `https://elmistr.158.101.238.166.sslip.io`. To try the endpoints: [Swagger](https://elmistr.158.101.238.166.sslip.io/swagger-ui/index.html).

- **Screens** below lists the calls of each screen, with the screen numbers of `Elmistr-app-screens.pdf`.
- **[Endpoints](#endpoints)** has the full request, the full response and the errors of each call.
- **[What is missing](#missing)** lists the screens of the design that have no endpoint yet, such as ratings.

The parent app does not use this backend yet, so when a screen calls what is a suggestion.

The fields come from the OpenAPI document of the backend, and the requests and responses are real calls with test data. The error examples are put together from the codes and texts of the backend. In examples, lists show at most two items, and tokens and passwords are replaced.

> This describes the code of 31 December 2026. **[screens](screens/README.md#parent-app)** has the same details as one file for each screen. The teacher app: [teacher-app-endpoints.md](teacher-app-endpoints.md).

## Seasons and sessions

- A **season** is a period with a first and a last day, such as a school year, with the groups of a teacher or a center. `SAVED` means that it has ended.
- A **session** is one lesson of a group. The teacher starts it, takes attendance and ends it. Parents can only look. They see the marks, behavior and report once the teacher has sent the report, and never the teacher's own notes on the attendance.

> **Changed on 30 December 2026.** In `study-groups`, `session` and `sessionId` are now `season` and `seasonId`.
>
> **Added on 31 December 2026.** [Finding a teacher](#teachers), [bookings](#bk-options), [payments](#payments) in cash or [online](#pay-online), and [refunds](#refunds).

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

Seasons with `status` `SAVED` have ended. Money is in Payments and refunds.

### Booking and paying

#### Find a teacher (3.1 to 3.4, 3.6, 3.7)

| When | Calls |
|---|---|
| Opens, moves the point, changes a filter, or scrolls | [`GET /api/teachers`](#teachers) |
| Shows the photos | [`GET /api/teachers/{id}/photo`](#teacher-photo) |
| Opens a teacher (3.4) | [`GET /api/teachers/{id}`](#teacher) |

`lat` and `lng` are the point to look around: where the phone is, or the area that the parent chose (3.3). The backend does not save it. Round it to 3 decimals, which is about 100 m, because it is in the address of the request. `childId` is "For" (3.3); leave it out for "For me" (3.7). The tabs are `place`: none for All, then `CENTER`, `STUDENT_HOME` for "My home" and `TEACHER_HOME`. The first of `places` is what the card shows, and each with `lat` is a pin. Homes are only shown roughly. When nothing is found (3.2), offer a bigger `distanceKm`. Ratings are not built yet, so there are none to show or filter by.

#### Book a teacher (4.1 to 4.4, 4.9, 4.10)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/bookings/options/{teacherId}`](#bk-options) |
| After each choice: the price and the payments | [`POST /api/me/bookings/quote`](#bk-quote) |
| Send request | [`POST /api/me/bookings`](#bk-new) |

The id of a teacher comes from [Find a teacher](#teachers), or from the teachers that the family already has (`GET /api/me/memberships`, or that of a child). Send `groupId` for a group, or one or two `slotIds` with a `place` for free times. `length` is `ONE_SESSION`, `SEVERAL_SESSIONS` (2 to 15), `TERM` (16 weeks) or `FULL_YEAR` (32 weeks). `payWith` is one of those in the options (4.2). The dates in the price are as if the teacher accepts today.

#### My bookings (4.5, 4.6, 4.11 to 4.13)

| When | Calls |
|---|---|
| Opens, or scrolls | [`GET /api/me/bookings`](#bk-list) |
| Opens one | [`GET /api/me/bookings/{id}`](#bk) |
| Agree to the offered group (4.11) | [`POST /api/me/bookings/{id}/accept-offer`](#bk-accept-offer) |
| No, thank you, or cancel (4.6) | [`POST /api/me/bookings/{id}/cancel`](#bk-cancel) |

`WAITING`: the teacher has until `answerBy`. `OFFERED`: compare `asked` with the rest, and answer before `answerBy`. `ACCEPTED`: the student is in the group, so bring the first payment in cash (4.13), or pay it online before `payBy` (see Pay online), or the seat is free again. `CONFIRMED`: the first payment has been marked, and the `address` is there. Closed: `DECLINED` with its reason, `NOT_ANSWERED`, `NOT_PAID`, `CANCELLED`, `ENDED` and `FINISHED`. Cancelling cannot be undone, but the parent can ask again.

#### Payments and refunds (5.3, 7.3, 7.4, 9.1, 9.6, 9.8)

| When | Calls |
|---|---|
| Opens | [`GET /api/me/payments/totals`](#totals)<br>[`GET /api/me/payments`](#payments)<br>[`GET /api/me/refunds`](#refunds) |
| Payments of one child: with `studentId` | [`GET /api/me/payments`](#payments) |
| Payment 2 of 4 (9.6) | [`GET /api/me/bookings/{id}`](#bk) |
| The refund arrived, or not (7.3, 7.4) | [`PUT /api/me/refunds/{id}`](#refund-answer) |

Only the teacher can mark a payment. `LATE` payments show until when the seat is kept in `seatKeptUntil` (9.8). `missed` sessions are already taken off `amount`. A receipt (9.2) is a payment with `status` `PAID`; `online` has the card and the receipt number. Cash has no receipt number.

#### Pay online (4.7, 4.8, 4.14, 4.15, 9.7)

| When | Calls |
|---|---|
| Opens: the ways to choose from | [`GET /api/me/payments/ways`](#pay-ways)<br>[`GET /api/me/bookings/{id}`](#bk) |
| Pay | [`POST /api/me/payments/{id}/online`](#pay-online) |
| The browser reached `/payment-done`, or was closed: ask until it is not `PENDING` | [`GET /api/me/online-payments/{id}`](#pay-status) |
| Payment done | [`GET /api/me/bookings/{id}`](#bk) |

Open `checkoutUrl` in a browser. The page that it ends on proves nothing: only `PAID` does. A refused card leaves it `PENDING`, because the page can be used again. `STORE` gives a code on that page to pay in a store within 2 days, and never after `payBy`. With `needsReview`, the money came too late or twice, and goes back to the parent.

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

<a id="teachers"></a>

### Find teachers nearby

`GET /api/teachers`

Needs `MY_BOOKINGS_READ`. The nearest first, from the point `lat` and `lng`, which are required. Only teachers who take new students and have a price for the grade of the student. Without `childId` I am the student. `distanceKm` is from 1 to 100, and a teacher who comes to the student must also travel that far. `maxPrice` is for one session. `days` can be repeated, and finds teachers who are free on one of them. Without a `place` those who only teach elsewhere, such as online, are left out: ask for `OTHER`, which ignores the distance. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `lat` | query | number | no |  |
| `lng` | query | number | no |  |
| `childId` | query | UUID | no |  |
| `subject` | query | text | no |  |
| `place` | query | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `distanceKm` | query | number | no | 3 |
| `maxPrice` | query | number | no |  |
| `days` | query | list of `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/teachers?lat=30.063&lng=31.338&childId=01a2cb6d-de41-7cc0-8794-4a80d14dfabd&distanceKm=10&days=SATURDAY&days=SUNDAY
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [FoundTeacherResponse](#foundteacherresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2cb6d-dfce-7dfb-801d-95d037c1f4ad",
        "fullName": "Nour Samir",
        "photoId": "01a2cb6d-e001-70c4-915d-b25fa55a084b",
        "subjects": [
          "ENGLISH",
          "MATH"
        ],
        "grades": [
          "PREP_3",
          "SEC_1"
        ],
        "yearsOfExperience": 6,
        "freeDays": [
          "SUNDAY",
          "MONDAY"
        ],
        "places": [
          {
            "place": "CENTER",
            "center": {
              "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
              "name": "سنتر النور"
            },
            "distanceKm": 0.0,
            "lat": 30.0626,
            "lng": 31.3379,
            "approximate": false,
            "price": 160
          },
          {
            "place": "STUDENT_HOME",
            "center": null,
            "distanceKm": 0.7,
            "lat": 30.0675,
            "lng": 31.3425,
            "approximate": true,
            "price": 210
          }
        ]
      },
      {
        "id": "01a2cb6d-d959-76e1-83b0-d328bdf0ce11",
        "fullName": "Hala Mostafa",
        "photoId": "01a2cb6d-d9c1-7266-94b2-b66bfeddacc2",
        "subjects": [
          "MATH",
          "PHYSICS"
        ],
        "grades": [
          "PREP_1",
          "PREP_2"
        ],
        "yearsOfExperience": 12,
        "freeDays": [
          "SUNDAY",
          "THURSDAY"
        ],
        "places": [
          {
            "place": "CENTER",
            "center": {
              "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
              "name": "سنتر النور"
            },
            "distanceKm": 0.0,
            "lat": 30.0626,
            "lng": 31.3379,
            "approximate": false,
            "price": 220
          }
        ]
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
| 400 | `INVALID_LOCATION` | not both of `lat` and `lng`, or not on the map | Send both the latitude and the longitude |
| 400 | `INVALID_PARAMETER` | `distanceKm` is not from 1 to 100, or an unknown `place` or day | A request parameter is missing or not valid |
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_LOCATION",
  "message": "Send both the latitude and the longitude",
  "data": null,
  "errors": {}
}
```

<a id="teacher-photo"></a>

### Get the photo of a teacher

`GET /api/teachers/{id}/photo`

Needs `MY_BOOKINGS_READ`. The image itself. Only a photo that an admin has checked. Not the base response: the bytes of the image. Keep it under its `photoId`, which changes with the photo. An error is still the base response.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/teachers/01a2cb6d-d959-76e1-83b0-d328bdf0ce11/photo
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
| 404 | `FILE_NOT_FOUND` | no checked photo, or no such active teacher | File not found |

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

<a id="teacher"></a>

### See a teacher

`GET /api/teachers/{id}`

Needs `MY_BOOKINGS_READ`. What a teacher tells parents, with the prices for the grade of the student and the weekly times. Without `childId` I am the student. Send `lat` and `lng` to get the distances. To book, see what the teacher offers.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `childId` | query | UUID | no |  |
| `lat` | query | number | no |  |
| `lng` | query | number | no |  |

```http
GET /api/teachers/01a2cb6d-d959-76e1-83b0-d328bdf0ce11?childId=01a2cb6d-de41-7cc0-8794-4a80d14dfabd&lat=30.063&lng=31.338
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [PublicTeacherResponse](#publicteacherresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2cb6d-d959-76e1-83b0-d328bdf0ce11",
    "fullName": "Hala Mostafa",
    "photoId": "01a2cb6d-d9c1-7266-94b2-b66bfeddacc2",
    "about": "I explain maths and physics step by step, with a short test every week.",
    "yearsOfExperience": 12,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "grades": [
      "PREP_1",
      "PREP_2"
    ],
    "idChecked": true,
    "degreeChecked": true,
    "takingNewStudents": true,
    "places": [
      {
        "place": "CENTER",
        "center": {
          "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
          "name": "سنتر النور"
        },
        "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
        "distanceKm": 0.0,
        "lat": 30.0626,
        "lng": 31.3379,
        "approximate": false,
        "maxDistanceKm": null,
        "groupSeats": null,
        "prices": [
          {
            "grade": "PREP_3",
            "place": "CENTER",
            "oneSession": 220,
            "severalSessions": 210,
            "term": 200,
            "fullYear": 190
          }
        ]
      },
      {
        "place": "STUDENT_HOME",
        "center": null,
        "address": null,
        "distanceKm": 11.8,
        "lat": 30.0425,
        "lng": 31.2175,
        "approximate": true,
        "maxDistanceKm": 10,
        "groupSeats": null,
        "prices": [
          {
            "grade": "PREP_3",
            "place": "STUDENT_HOME",
            "oneSession": 270,
            "severalSessions": 260,
            "term": 250,
            "fullYear": 240
          }
        ]
      }
    ],
    "times": [
      {
        "day": "SATURDAY",
        "date": null,
        "startTime": "10:00",
        "minutes": 90,
        "free": true
      },
      {
        "day": "SATURDAY",
        "date": null,
        "startTime": "13:00",
        "minutes": 90,
        "free": true
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 400 | `INVALID_LOCATION` | not both of `lat` and `lng`, or not on the map | Send both the latitude and the longitude |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

<a id="bk-options"></a>

### See what a teacher offers

`GET /api/me/bookings/options/{teacherId}`

Needs `MY_BOOKINGS_READ`. The groups for the grade of the student, the free times and the prices. Without `childId` I am the student.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `teacherId` | path | UUID | yes |  |
| `childId` | query | UUID | no |  |

```http
GET /api/me/bookings/options/01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b?childId=01a2c9a2-aff8-7558-9f19-8cc9987bf3e0
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingOptionsResponse](#bookingoptionsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "teacher": {
      "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
      "fullName": "Hala Mostafa"
    },
    "takingNewStudents": true,
    "groups": [
      {
        "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c9a2-b03a-74fd-a768-f5298ecb3c47",
          "name": "سنتر النور"
        },
        "slots": [
          {
            "id": "01a2c9a2-b210-7fce-8a78-8133e522ccec",
            "day": "SUNDAY",
            "date": null,
            "startTime": "16:00",
            "minutes": 90
          },
          {
            "id": "01a2c9a2-b211-70d9-a87d-c850b58dc400",
            "day": "MONDAY",
            "date": "2027-01-04",
            "startTime": "16:00",
            "minutes": 90
          }
        ],
        "seatsLeft": 9,
        "endDate": "2027-05-31"
      },
      {
        "id": "01a2c9a2-b2e0-7add-a580-b10581810a9b",
        "name": "Prep 2 Exam revision",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c9a2-aa23-7991-a822-193f91d8cbe0",
          "name": "Nile Learning Center"
        },
        "slots": [
          {
            "id": "01a2c9a2-b2dd-7c8f-84d6-6ab41d4983a5",
            "day": "FRIDAY",
            "date": "2027-01-01",
            "startTime": "18:00",
            "minutes": 90
          },
          {
            "id": "01a2c9a2-b2dd-7d64-96c6-a7e50cc3d481",
            "day": "FRIDAY",
            "date": "2027-01-08",
            "startTime": "18:00",
            "minutes": 90
          }
        ],
        "seatsLeft": 29,
        "endDate": "2027-05-31"
      }
    ],
    "freeSlots": [
      {
        "slot": {
          "id": "01a2c9a2-b358-747e-8d34-07346462ab5d",
          "day": "SUNDAY",
          "date": null,
          "startTime": "08:00",
          "minutes": 90
        },
        "seasonId": "01a2c9a2-b1c3-7f22-8a97-5a557bf60584",
        "endDate": "2027-05-31"
      },
      {
        "slot": {
          "id": "01a2c9a2-b358-7595-80df-b8d4d177b2f9",
          "day": "THURSDAY",
          "date": null,
          "startTime": "08:00",
          "minutes": 90
        },
        "seasonId": "01a2c9a2-b1c3-7f22-8a97-5a557bf60584",
        "endDate": "2027-05-31"
      }
    ],
    "prices": [
      {
        "grade": "PREP_2",
        "place": "CENTER",
        "oneSession": 200,
        "severalSessions": 190,
        "term": 180,
        "fullYear": 170
      },
      {
        "grade": "PREP_2",
        "place": "STUDENT_HOME",
        "oneSession": 250,
        "severalSessions": 240,
        "term": 230,
        "fullYear": 220
      }
    ],
    "payWith": [
      "CASH",
      "ONLINE"
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

<a id="bk-quote"></a>

### See what a booking would cost

`POST /api/me/bookings/quote`

Needs `MY_BOOKINGS_READ`. Saves nothing. Gives the same errors as sending it. The dates are as if it started tomorrow.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `teacherId` | UUID | yes |  |
| `childId` | UUID | no | Null when I am the student |
| `groupId` | UUID | no | One of the groups in the options. The student comes to all of its lessons |
| `slotIds` | list of UUID | no | at least one; at most 2; One or two of the free times in the options, for which the teacher then makes a group |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only with `slotIds` |
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | yes |  |
| `sessions` | number | no | Only for `SEVERAL_SESSIONS`, and needed then |
| `note` | text | no | up to 500 characters |
| `payWith` | `CASH` \| `ONLINE` | no | One of `payWith` in the options. Left out means `CASH` |

```http
POST /api/me/bookings/quote
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "teacherId": "01a2c982-9825-7b16-9af1-61ed26afb690",
  "childId": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
  "groupId": "01a2c982-9f38-72f5-8461-b62c89982832",
  "length": "TERM",
  "note": "She is shy at first."
}
```

#### Response

Status 200: `data` is [BookingQuoteResponse](#bookingquoteresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "sessions": 17,
    "price": 180,
    "total": 3060,
    "payments": [
      {
        "number": 1,
        "sessions": 5,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03"
      },
      {
        "number": 2,
        "sessions": 4,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30"
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 409 | `TEACHER_NOT_BOOKABLE` | `takingNewStudents` is false, and the student does not learn with them | This teacher is not taking new students |
| 400 | `BOOKING_NEEDS_TIMES` | send `groupId`, or `slotIds` with `place` | Choose either a group, or one or two free times with a place |
| 400 | `VALIDATION_FAILED` | `sessions` is missing for `SEVERAL_SESSIONS`, or sent for another length | Some fields are not valid |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher in an open season | Group not found |
| 409 | `GROUP_FULL` | no seat is left | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TIME_TAKEN` | a slot is not free any more, or the two are at the same time | This time is no longer free, please choose another |
| 409 | `BOOKING_EXISTS` | the student has an open booking with this teacher in this season | This student already has a booking or a request with this teacher |
| 400 | `PLACE_NOT_TAUGHT` | the teacher does not teach there | Add this place to your places and prices before creating a group there |
| 409 | `PAYMENT_WAY_OFF` | `payWith` is not one of those in the options | This teacher cannot be paid in this way now. Please choose another |
| 409 | `BOOKING_NO_PRICE` | no price for this grade and place | The teacher has not set a price for this grade at this place |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

<a id="bk-new"></a>

### Ask for a booking

`POST /api/me/bookings`

Needs `MY_BOOKINGS_UPDATE`. The teacher has 24 hours to answer, but never longer than until the first lesson. The price stays that of now. A student has one open booking with each teacher in a season.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `teacherId` | UUID | yes |  |
| `childId` | UUID | no | Null when I am the student |
| `groupId` | UUID | no | One of the groups in the options. The student comes to all of its lessons |
| `slotIds` | list of UUID | no | at least one; at most 2; One or two of the free times in the options, for which the teacher then makes a group |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only with `slotIds` |
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | yes |  |
| `sessions` | number | no | Only for `SEVERAL_SESSIONS`, and needed then |
| `note` | text | no | up to 500 characters |
| `payWith` | `CASH` \| `ONLINE` | no | One of `payWith` in the options. Left out means `CASH` |

```http
POST /api/me/bookings
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "teacherId": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
  "childId": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
  "groupId": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
  "length": "TERM",
  "note": "She is shy at first.",
  "payWith": "ONLINE"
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
      "id": "01a2c9a3-c157-7c31-a5ea-5a6f4cb72f14",
      "status": "WAITING",
      "teacher": {
        "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c9a2-aff6-7435-89e0-442a43819d0a",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c9a2-b210-7fce-8a78-8133e522ccec",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c9a2-b211-70d9-a87d-c850b58dc400",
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
      "createdAt": "2026-12-31T01:08:02.007782Z",
      "answerBy": "2027-01-01T01:08:02.007676Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": null,
      "lastDate": null,
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "ONLINE",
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
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 409 | `TEACHER_NOT_BOOKABLE` | `takingNewStudents` is false, and the student does not learn with them | This teacher is not taking new students |
| 400 | `BOOKING_NEEDS_TIMES` | send `groupId`, or `slotIds` with `place` | Choose either a group, or one or two free times with a place |
| 400 | `VALIDATION_FAILED` | `sessions` is missing for `SEVERAL_SESSIONS`, or sent for another length | Some fields are not valid |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher in an open season | Group not found |
| 409 | `GROUP_FULL` | no seat is left | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TIME_TAKEN` | a slot is not free any more, or the two are at the same time | This time is no longer free, please choose another |
| 409 | `BOOKING_EXISTS` | the student has an open booking with this teacher in this season | This student already has a booking or a request with this teacher |
| 400 | `PLACE_NOT_TAUGHT` | the teacher does not teach there | Add this place to your places and prices before creating a group there |
| 409 | `PAYMENT_WAY_OFF` | `payWith` is not one of those in the options | This teacher cannot be paid in this way now. Please choose another |
| 409 | `BOOKING_NO_PRICE` | no price for this grade and place | The teacher has not set a price for this grade at this place |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

<a id="bk-list"></a>

### List my bookings

`GET /api/me/bookings`

Needs `MY_BOOKINGS_READ`. The latest first. `studentId` is that of a child, or mine. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `studentId` | query | UUID | no |  |
| `status` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/bookings?studentId=01a2c982-9d10-7737-bd6c-4d7da05a777a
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
      {
        "id": "01a2c982-d527-7dce-80fe-44fb8ed29329",
        "status": "DECLINED",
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
        "note": null,
        "createdAt": "2026-12-31T00:32:04.391914Z",
        "answerBy": "2027-01-01T00:32:04.391782Z",
        "closedAt": "2026-12-31T00:32:04.400965Z",
        "declineReason": "FULL",
        "message": "The group is full this month.",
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

<a id="bk"></a>

### Get one of my bookings with its payments and refunds

`GET /api/me/bookings/{id}`

Needs `MY_BOOKINGS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/bookings/01a2c9a3-bec8-7218-82d8-f5f91da0eaf8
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
      "id": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
      "status": "CONFIRMED",
      "teacher": {
        "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c9a2-aff6-7435-89e0-442a43819d0a",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c9a2-b210-7fce-8a78-8133e522ccec",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c9a2-b211-70d9-a87d-c850b58dc400",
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
      "createdAt": "2026-12-31T01:08:01.352182Z",
      "answerBy": "2027-01-01T01:08:01.351869Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 900,
      "notPaid": 2160,
      "late": false,
      "payWith": "ONLINE",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8",
        "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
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
        "group": {
          "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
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
        "method": "ONLINE",
        "paidAt": "2026-12-31T01:08:01.733985Z",
        "markedBy": null,
        "online": {
          "way": "CARD",
          "cardEnding": "2346",
          "receiptNumber": "901501512"
        }
      },
      {
        "id": "01a2c9a3-bf09-727e-a62c-379c18ca78c9",
        "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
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
        "group": {
          "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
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
        "method": "ONLINE",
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
| 404 | `BOOKING_NOT_FOUND` | no such booking of this user | Booking not found |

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

<a id="bk-accept-offer"></a>

### Accept the group that the teacher offered

`POST /api/me/bookings/{id}/accept-offer`

Needs `MY_BOOKINGS_UPDATE`. Only while the booking is `OFFERED`. To refuse it, cancel the booking.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/bookings/01a2c982-d50e-78bc-ab12-8aa5c85ca6c3/accept-offer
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
      "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
      "status": "ACCEPTED",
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
      "firstDate": "2027-01-06",
      "lastDate": "2027-01-06",
      "paid": 0,
      "notPaid": 230,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b4c6-7ecc-ab77-685e87145571",
        "bookingId": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
          "fullName": "حمزة خالد"
        },
        "group": {
          "id": "01a2c982-9f55-7b3f-943c-1860b08895e2",
          "name": "Private"
        },
        "number": 1,
        "sessions": 1,
        "missed": 0,
        "price": 230,
        "amount": 230,
        "firstDate": "2027-01-06",
        "lastDate": "2027-01-06",
        "dueDate": "2027-01-06",
        "seatKeptUntil": "2027-01-13",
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
| 404 | `BOOKING_NOT_FOUND` | no such booking of this user | Booking not found |
| 409 | `BOOKING_NOT_WAITING` | not `OFFERED`, or `answerBy` has passed | This request has already been answered or closed |
| 409 | `GROUP_FULL` | the seats are taken | There are not enough seats in this group |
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

<a id="bk-cancel"></a>

### Cancel a booking

`POST /api/me/bookings/{id}/cancel`

Needs `MY_BOOKINGS_UPDATE`. Only before the first payment. If the student was already in the group, they leave it. Lessons they came to are still to be paid.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/bookings/01a2c982-d50e-78bc-ab12-8aa5c85ca6c3/cancel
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
      "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
      "status": "CANCELLED",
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
      "closedAt": "2026-12-31T00:34:07.195050Z",
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-06",
      "lastDate": "2027-01-06",
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b4c6-7ecc-ab77-685e87145571",
        "bookingId": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
          "fullName": "حمزة خالد"
        },
        "group": {
          "id": "01a2c982-9f55-7b3f-943c-1860b08895e2",
          "name": "Private"
        },
        "number": 1,
        "sessions": 1,
        "missed": 0,
        "price": 230,
        "amount": 230,
        "firstDate": "2027-01-06",
        "lastDate": "2027-01-06",
        "dueDate": "2027-01-06",
        "seatKeptUntil": "2027-01-13",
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
| 404 | `BOOKING_NOT_FOUND` | no such booking of this user | Booking not found |
| 409 | `BOOKING_PAID` | ask the teacher to end it | This booking has been paid. Ask the teacher to end it |
| 409 | `BOOKING_CLOSED` | it is closed already | This booking is closed |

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

<a id="totals"></a>

### Get my totals

`GET /api/me/payments/totals`

Needs `MY_BOOKINGS_READ`. `received` is what I paid. `from` and `to` only limit what was paid and refunded.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |

```http
GET /api/me/payments/totals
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
    "received": 1120,
    "notPaid": 0,
    "upcoming": 3360,
    "toRefund": 0,
    "refunded": 0
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="payments"></a>

### List my payments

`GET /api/me/payments`

Needs `MY_BOOKINGS_READ`. In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `studentId` | query | UUID | no |  |
| `status` | query | `DUE` \| `LATE` \| `PAID` \| `NO_CHARGE` \| `CANCELLED` | no |  |
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/payments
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
        "id": "01a2c982-d453-7041-8d36-d23d31636222",
        "bookingId": "01a2c982-d44c-7eb4-97e4-000ff9a344c4",
        "teacher": {
          "id": "01a2c982-98ec-7ced-aba0-0331ab9b2f08",
          "fullName": "طارق فؤاد"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c91-793b-9107-40bd232ab1e7",
          "fullName": "يوسف خالد"
        },
        "group": {
          "id": "01a2c982-9f75-7441-b013-4ed9bb51438b",
          "name": "سادسة ابتدائي"
        },
        "number": 4,
        "sessions": 8,
        "missed": 0,
        "price": 140,
        "amount": 1120,
        "firstDate": "2027-03-25",
        "lastDate": "2027-04-19",
        "dueDate": "2027-03-24",
        "seatKeptUntil": "2027-03-31",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c982-d452-7f81-945f-8ee83cba38f1",
        "bookingId": "01a2c982-d44c-7eb4-97e4-000ff9a344c4",
        "teacher": {
          "id": "01a2c982-98ec-7ced-aba0-0331ab9b2f08",
          "fullName": "طارق فؤاد"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c91-793b-9107-40bd232ab1e7",
          "fullName": "يوسف خالد"
        },
        "group": {
          "id": "01a2c982-9f75-7441-b013-4ed9bb51438b",
          "name": "سادسة ابتدائي"
        },
        "number": 3,
        "sessions": 8,
        "missed": 0,
        "price": 140,
        "amount": 1120,
        "firstDate": "2027-02-25",
        "lastDate": "2027-03-22",
        "dueDate": "2027-02-24",
        "seatKeptUntil": "2027-03-03",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 5,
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

<a id="refunds"></a>

### List my refunds

`GET /api/me/refunds`

Needs `MY_BOOKINGS_READ`. The latest first. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `status` | query | `TO_REFUND` \| `REFUNDED` \| `NOT_RECEIVED` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/refunds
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
        "status": "NOT_RECEIVED",
        "method": "CASH",
        "createdAt": "2026-12-31T00:34:07.065438Z",
        "refundedAt": "2026-12-31T00:34:07.098881Z"
      },
      {
        "id": "01a2c982-d5e5-7fdf-96dc-8a49255c7c44",
        "bookingId": "01a2c982-d543-7445-a5dd-22d675673a2a",
        "teacher": {
          "id": "01a2c982-98ec-7ced-aba0-0331ab9b2f08",
          "fullName": "طارق فؤاد"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d12-74d0-aee4-6f120d3e57df",
          "fullName": "Fares Badr"
        },
        "sessions": 20,
        "amount": 2000,
        "status": "TO_REFUND",
        "method": null,
        "createdAt": "2026-12-31T00:32:04.582057Z",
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

<a id="refund-answer"></a>

### Say whether a refund arrived

`PUT /api/me/refunds/{id}`

Needs `MY_BOOKINGS_UPDATE`. Only after the teacher marked it as paid back. With `received` false the teacher sees that it did not arrive, and with true it is settled.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `received` | true or false | yes |  |

```http
PUT /api/me/refunds/01a2c984-b459-7656-8888-ee5683087984
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "received": false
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
    "status": "NOT_RECEIVED",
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
| 404 | `REFUND_NOT_FOUND` | no such refund of this user | Refund not found |
| 409 | `REFUND_NOT_DONE` | the teacher has not marked it yet | The teacher has not marked this refund as paid back yet |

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

<a id="pay-ways"></a>

### List the ways to pay online

`GET /api/me/payments/ways`

Needs `MY_BOOKINGS_READ`. Empty when nobody can pay online now.

#### Request

```http
GET /api/me/payments/ways
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of `CARD`, `WALLET` and `STORE`.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    "CARD",
    "WALLET"
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](#any-error).

<a id="pay-online"></a>

### Pay a payment online

`POST /api/me/payments/{id}/online`

Needs `MY_BOOKINGS_UPDATE`. Open `checkoutUrl` in a browser. When it reaches `/payment-done`, close the browser and ask for this online payment again until it is not `PENDING`. Also for a booking that began in cash, when the teacher takes online payments. Asking again gives the same page while it still works.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | yes |  |

```http
POST /api/me/payments/01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8/online
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "way": "CARD"
}
```

#### Response

Status 201: `data` is [OnlinePaymentResponse](#onlinepaymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "395bd701-6d96-49f0-8474-7682542ea66c",
    "paymentId": "01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8",
    "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
    "way": "CARD",
    "amount": 900,
    "status": "PENDING",
    "checkoutUrl": "https://accept.paymob.com/unifiedcheckout/?publicKey=egy_pk_test_x&clientSecret=egy_csk_test_x",
    "expiresAt": "2026-12-31T02:08:01.660355Z",
    "paidAt": null,
    "cardEnding": null,
    "receiptNumber": null,
    "needsReview": false
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this user | Payment not found |
| 409 | `PAYMENT_NOT_DUE` | it is paid, or not needed any more | This payment is already paid or is not needed any more |
| 409 | `BOOKING_CLOSED` | `payBy` has passed | This booking is closed |
| 409 | `PAYMENT_WAY_OFF` | the teacher cannot be paid online now | This teacher cannot be paid in this way now. Please choose another |
| 409 | `PAYMENT_NEEDS_PHONE` | the account has no phone number | Add a mobile number to your account first, the payment company asks for it |
| 503 | `PAYMENT_UNAVAILABLE` | this way is off, or the payment company does not answer | Paying online does not work right now. Try again later, or pay in cash |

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

<a id="pay-status"></a>

### Get an online payment

`GET /api/me/online-payments/{id}`

Needs `MY_BOOKINGS_READ`. A card that was refused leaves it `PENDING`, because the page can be used again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/online-payments/395bd701-6d96-49f0-8474-7682542ea66c
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [OnlinePaymentResponse](#onlinepaymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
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
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such online payment of this user | Payment not found |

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
| 409 | `CHILD_EXISTS` | the user already has a child with this name | You already have a child with this name |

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
| 409 | `CHILD_EXISTS` | another child of the user has this name | You already have a child with this name |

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
| 409 | `STUDENT_HAS_BOOKING` | a booking is running: cancel it, or ask the teacher to end it | This student has a booking. Use its payments, or end it first |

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

### FoundTeacherResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `photoId` | UUID | yes | Null without a checked photo. It changes with the photo. Get it from `GET /api/teachers/{id}/photo` |
| `subjects` | list of text | no |  |
| `grades` | list of text | no |  |
| `yearsOfExperience` | number | yes |  |
| `freeDays` | list of `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | Days with a free time, or with a seat in a group for the grade at one of these places. Saturday first |
| `places` | list of [FoundPlaceResponse](#foundplaceresponse) | no | Only those that match the search, the nearest first. Show the first one in the list |

### PublicTeacherResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `photoId` | UUID | yes | Null without a checked photo. It changes with the photo. Get it from `GET /api/teachers/{id}/photo` |
| `about` | text | yes |  |
| `yearsOfExperience` | number | yes |  |
| `subjects` | list of text | no |  |
| `grades` | list of text | no |  |
| `idChecked` | true or false | no | An admin checked both sides of the ID |
| `degreeChecked` | true or false | no | An admin checked a certificate |
| `takingNewStudents` | true or false | no | When false, only students who already learn with the teacher can book |
| `places` | list of [PublicPlaceResponse](#publicplaceresponse) | no | The nearest first. A teacher with several centers has one for each |
| `times` | list of [PublicTimeResponse](#publictimeresponse) | no | Times in seasons that have not ended, Saturday first |

### BookingOptionsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `teacher` | [PersonOption](#personoption) | no |  |
| `takingNewStudents` | true or false | no | When false, only students who already learn with the teacher can book |
| `groups` | list of [BookableGroup](#bookablegroup) | no | Those for the grade of the student, also full ones, in seasons that have not ended |
| `freeSlots` | list of [BookableSlot](#bookableslot) | no | Times without a group |
| `prices` | list of [PriceResponse](#priceresponse) | no | EGP for one session, for the grade of the student. All grades when it is not known |
| `payWith` | list of `CASH` \| `ONLINE` | no | How this teacher can be paid now |

### BookingQuoteResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `sessions` | number | no |  |
| `price` | number | no |  |
| `total` | number | no |  |
| `payments` | list of [PlannedPayment](#plannedpayment) | no |  |

### BookingDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `booking` | [BookingResponse](#bookingresponse) | no |  |
| `payments` | list of [PaymentResponse](#paymentresponse) | no |  |
| `refunds` | list of [RefundResponse](#refundresponse) | no |  |
| `unusedSessions` | number | no | Paid sessions that the student missed and that no payment can be reduced for. They are refunded when the student leaves the group |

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

### MoneyResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `received` | number | no | Between `from` and `to`, or ever |
| `notPaid` | number | no | Due today or before |
| `upcoming` | number | no | Due later |
| `toRefund` | number | no | Not refunded yet, or the parent says it did not arrive |
| `refunded` | number | no | Between `from` and `to`, or ever. It is not taken off `received` |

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

### FoundPlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | Only for `CENTER` |
| `distanceKm` | number | yes | From the point that was sent, in a straight line. For `STUDENT_HOME`, how far the teacher comes. Null for `OTHER` |
| `lat` | number | yes |  |
| `lng` | number | yes |  |
| `approximate` | true or false | no | True for homes: the point and the distance can be a few hundred metres off, so nobody learns where a teacher lives |
| `price` | number | no | EGP for one session. The lowest one when the grade is not known |

### PublicPlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | Only for `CENTER` |
| `address` | text | yes | Of the center, or what `OTHER` is, such as online. That of a home is never sent |
| `distanceKm` | number | yes | Null when no point was sent, or when the place has none |
| `lat` | number | yes |  |
| `lng` | number | yes |  |
| `approximate` | true or false | no | True for homes: the point and the distance can be a few hundred metres off |
| `maxDistanceKm` | number | yes | Only for `STUDENT_HOME`: how far the teacher travels |
| `groupSeats` | number | yes | Seats of the largest group for the grade here. Null without a group |
| `prices` | list of [PriceResponse](#priceresponse) | no | For the grade of the student. All grades when it is not known. Empty when the teacher has no price for it here |

### PublicTimeResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | Null when it repeats every week |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `free` | true or false | no | False when it is full, or for another grade |

### PersonOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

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

### BookableSlot

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `slot` | [SlotResponse](#slotresponse) | no |  |
| `seasonId` | UUID | no |  |
| `endDate` | date `2028-09-16` | no |  |

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |

### PlannedPayment

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `number` | number | no |  |
| `sessions` | number | no |  |
| `amount` | number | no |  |
| `firstDate` | date `2028-09-16` | no |  |
| `lastDate` | date `2028-09-16` | no |  |
| `dueDate` | date `2028-09-16` | no |  |

### BookingStudent

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes |  |

### GroupOption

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

### AskedFor

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `sessions` | number | no |  |
| `price` | number | no |  |
| `total` | number | no |  |

### PaidOnline

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `cardEnding` | text | yes |  |
| `receiptNumber` | text | yes |  |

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

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### GroupTeacher

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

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

<a id="missing"></a>

## What is missing

Screens of the design that this backend cannot serve yet, or only in part. No paths are proposed here, because their rules have to be decided first.

| Design | Screens | Backend today |
|---|---|---|
| 1.1 to 1.4 | Create an account | Ready: `POST /api/auth/codes`, `POST /api/auth/register/user`. The text of the terms is missing |
| 3.1 to 3.4, 3.6, 3.7 | Find a teacher | Ready: `GET /api/teachers`, `GET /api/teachers/{id}`. Missing: ratings |
| 3.5 | Ratings and comments | Missing |
| 4.1 to 4.15 | Book and pay | Ready: `/api/me/bookings`, `POST /api/me/payments/{id}/online`. Missing: undoing a cancelled request, and the first day that the parent chooses |
| 5.1, 5.3, 5.6, 5.7 | Follow the child | Missing: notifications, comments and messages. The payments (5.3) are ready: `GET /api/me/payments` |
| 6.1 | Children's timetable | Can be built: `GET /api/me/children/{id}/study-groups` has the lesson times, and `GET /api/me/children/{id}/attendance` who came |
| 6.2, 6.3 | Tell about an absence | Missing |
| 7.1, 7.2 | Approve a move | Missing |
| 8.1, 8.2 | Rate the teacher | Missing |
| 9.3 | Can’t take new payments | Partly: starting an online payment is refused with `PAYMENT_WAY_OFF` |
| 9.4, 9.5 | A session that did not happen | Missing |
| 10.1, 10.2 | Account and details | Ready: `GET` and `PATCH /api/me`. A new number needs a code: `PUT /api/me/phone`. Notification choices are missing |
| 10.6 | Saved teachers | Missing. `GET /api/me/memberships` gives the teachers they learn with |
| 10.11, 10.12 | Help, report a problem | Missing: sending a problem |
| 10.13 | Delete account | Missing. The app stores require it |
| 11.4, 11.5 | Keep the seat | Missing |
| 11.6 | Past years | Partly: `study-groups` and `attendance` include seasons that have ended. The payments are in `GET /api/me/payments` |

Signing in with Google, Apple or Facebook (`POST /api/auth/social`, and `POST /api/me/social-accounts` to link an account) is built but off until an admin of the server configures it.
