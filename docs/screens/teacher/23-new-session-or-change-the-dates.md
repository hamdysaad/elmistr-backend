# New session, or change the dates

Teacher app, design screen 12.2, 12.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Create session | [`POST /api/me/teacher/sessions`](#session-new)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Save changes | [`PATCH /api/me/teacher/sessions/{id}`](#session-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |
| Delete this session | [`DELETE /api/me/teacher/sessions/{id}`](#session-delete)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

## Endpoints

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

Only the [errors any call can give](../README.md#any-error).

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

## Fields of the answers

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

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |
