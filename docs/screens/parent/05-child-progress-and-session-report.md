# Child progress and session report

Parent app, design screen 5.2, 5.4, 5.5. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The marks, behavior, topic, homework and note of a session are null until the teacher has sent its report. The answer has everything that the session report (5.5) shows, except the payment and the comment.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/children`](#children)<br>[`GET /api/me/children/{id}/study-groups`](#child-groups) |
| For each teacher, with `teacherId` | [`GET /api/me/children/{id}/attendance`](#child-attendance) |

## Endpoints

<a id="children"></a>

### List, one page at a time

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

## Fields of the answers

### Page

| Field | Type | Notes |
|---|---|---|
| `items` | list | in order |
| `page` | number | starts at 0 |
| `size` | number | up to 100 |
| `totalItems` | number | |
| `totalPages` | number | there is more while `page + 1 < totalPages` |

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

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
