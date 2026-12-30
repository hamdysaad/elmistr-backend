# Log in

Parent app, design screen 2.1 to 2.6. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Log in | [`POST /api/auth/login/mobile`](#login) |
| Log in with a code, with `purpose` `LOGIN` | [`POST /api/auth/codes`](#send-code) |
| The login code is complete | [`POST /api/auth/login-with-code`](#login-code) |

## Endpoints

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

## Fields of the answers

### MobileAuthResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `user` | [MobileUserResponse](#mobileuserresponse) | no |  |
| `tokens` | [TokenResponse](#tokenresponse) | no |  |

### AuthResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `user` | [UserResponse](#userresponse) | no |  |
| `tokens` | [TokenResponse](#tokenresponse) | no |  |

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

### TokenResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `accessToken` | text | no |  |
| `refreshToken` | text | no |  |
| `expiresInSeconds` | number | no |  |
| `tokenType` | text | no |  |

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
