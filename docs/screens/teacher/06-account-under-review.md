# Account under review

Teacher app, design screen 1.7. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Shown while `reviewRequestedAt` is set. The teacher may open the app and prepare sessions, but cannot add new students yet.

## Calls

| When | Endpoints |
|---|---|
| Pull down | [`GET /api/me`](#me) |

## Endpoints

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

Only the [errors any call can give](../README.md#any-error).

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
