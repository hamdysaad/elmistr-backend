# New season, or change the dates

Teacher app, design screen 12.2, 12.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Create season | [`POST /api/me/teacher/seasons`](#season-new)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Save changes | [`PATCH /api/me/teacher/seasons/{id}`](#season-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Delete this season | [`DELETE /api/me/teacher/seasons/{id}`](#season-delete)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

## Endpoints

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

Only the [errors any call can give](../README.md#any-error).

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

## Fields of the answers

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

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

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

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |
