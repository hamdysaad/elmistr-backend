# Change your mobile number

Teacher app, design screen 11.1. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Send code | [`POST /api/me/phone/code`](#phone-code) |
| Send again, with the chosen `channel` | [`GET /api/auth/codes/channels`](#code-channels)<br>[`POST /api/me/phone/code`](#phone-code) |
| The code is complete | [`PUT /api/me/phone`](#phone) |

## Endpoints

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

Only the [errors any call can give](../README.md#any-error).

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

## Fields of the answers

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
