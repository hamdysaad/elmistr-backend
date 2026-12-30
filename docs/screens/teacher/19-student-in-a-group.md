# Student in a group

Teacher app, design screen 6.7. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/groups/{id}`](#group) |
| Changes how they pay, or paid in cash | [`PATCH /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-save) |
| Remove | [`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`](#student-remove)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Sessions, marks and behavior, not built in the app yet | [`GET /api/me/teacher/students/{studentId}/attendance`](#student-attendance) |

## Endpoints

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

Needs `MY_SEASONS_UPDATE`. Fields left out are not changed.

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
PATCH /api/me/teacher/groups/01a2c88e-2236-737c-9f0f-c314f020e640/students/CHILD/01a2c88e-2254-72ac-b9be-a6bac2b05d87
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
    "id": "01a2c88e-2254-72ac-b9be-a6bac2b05d87",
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
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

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

Needs `MY_SEASONS_UPDATE`. They stay a student of the teacher.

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

<a id="student-attendance"></a>

### Get the attendance of a student

`GET /api/me/teacher/students/{studentId}/attendance`

Needs `MY_SESSIONS_READ`. Only in my sessions, the latest first, with the totals, marks, behavior and reports. `studentId` is of the user or child. Empty for someone who was in none.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `studentId` | path | UUID | yes |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/students/01a2c88e-22b7-74b8-af29-18211846acb1/attendance?page=0&size=20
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
    "presentCount": 19,
    "lateCount": 6,
    "absentCount": 4,
    "quizAverage": 7.6,
    "greatCount": 17,
    "goodCount": 6,
    "needsCareCount": 2,
    "sessions": {
      "items": [
        {
          "id": "01a2c88e-273e-74e9-a190-decd525bd612",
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
            "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
            "name": "Prep 3 Intensive"
          },
          "date": "2026-12-30",
          "startTime": "10:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "LATE",
          "note": "Ten minutes late",
          "mark": 8,
          "behavior": "GREAT",
          "topic": "Similar triangles",
          "homework": "Workbook page 42, questions 1 to 6",
          "homeworkDue": "2027-01-03",
          "parentNote": "Solved both proofs alone today.",
          "reportSentAt": "2026-12-30T20:04:49.118766Z"
        },
        {
          "id": "01a2c88e-2311-7dc6-b7cb-686989490945",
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
            "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
            "name": "Prep 3 Intensive"
          },
          "date": "2026-12-29",
          "startTime": "13:00",
          "minutes": 90,
          "status": "ENDED",
          "attendance": "PRESENT",
          "note": null,
          "mark": 10,
          "behavior": "GREAT",
          "topic": "Revision of the last lesson",
          "homework": "Workbook, the next two pages",
          "homeworkDue": "2027-01-05",
          "parentNote": null,
          "reportSentAt": "2026-12-29T12:30:00Z"
        }
      ],
      "page": 0,
      "size": 20,
      "totalItems": 29,
      "totalPages": 2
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

## Fields of the answers

### GroupDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `group` | [GroupResponse](#groupresponse) | no |  |
| `students` | list of [GroupStudentResponse](#groupstudentresponse) | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |
| `studentProgress` | list of [StudentProgressResponse](#studentprogressresponse) | no | in the same order as `students` |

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

### StudentProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `attendedCount` | number | no | in this season, also late |
| `sessionCount` | number | no | how many they were expected in |
| `quizAverage` | number | yes | out of 10; null without marks |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### GroupProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `groupId` | UUID | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |

### PageResponseStudentSessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `items` | list of [StudentSessionResponse](#studentsessionresponse) | no |  |
| `page` | number | no |  |
| `size` | number | no |  |
| `totalItems` | number | no |  |
| `totalPages` | number | no |  |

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

### TeacherOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `subjects` | list of text | no |  |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
