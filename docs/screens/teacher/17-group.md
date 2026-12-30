# Group

Teacher app, design screen 6.3, 6.4, 14.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Read only when its session is `SAVED`.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session)<br>[`GET /api/grades/options`](#grades) |
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |

## Endpoints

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

Only the [errors any call can give](../README.md#any-error).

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

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |

### GroupDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `group` | [GroupResponse](#groupresponse) | no |  |
| `students` | list of [GroupStudentResponse](#groupstudentresponse) | no |  |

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
