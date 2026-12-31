# Move a student

Teacher app, design screen 7.1, 7.2. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Saving a group replaces everyone in it, so always read it first.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Move: reads who is in the new group, then saves them with the student added | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Undo, back to the group before | [`GET /api/me/teacher/groups/{id}`](#group)<br>[`PUT /api/me/teacher/groups/{id}/students`](#students-save) |
| Undo, for one who had no group | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove) |

## Endpoints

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
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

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
| 409 | `PLAN_FULL` | more students than the plan allows; the text names the next plan and its price | The Free plan is full: it is for up to 20 students. The next plan is Start, for 149 EGP a month or 1,190 EGP a season |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |
| 409 | `BOOKING_OTHER_PRICE` | a student with a booking would move to a group with another grade, place or number of lessons a week | This student has a booking, so they can only move to a group with the same grade and place that meets as often |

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

Needs `MY_SEASONS_UPDATE`. They stay a student of the teacher. With a booking, this ends it: paid sessions that were not used become a refund.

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
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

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

### GroupDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `group` | [GroupResponse](#groupresponse) | no |  |
| `students` | list of [GroupStudentResponse](#groupstudentresponse) | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |
| `studentProgress` | list of [StudentProgressResponse](#studentprogressresponse) | no | in the same order as `students` |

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

### StudentProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `attendedCount` | number | no | in this season, also late |
| `sessionCount` | number | no | how many they were expected in |
| `quizAverage` | number | yes | out of 10; null without marks |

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
