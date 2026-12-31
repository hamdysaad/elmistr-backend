# Saved session

Teacher app, design screen 14.4. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/sessions/{id}`](#sess) |

## Endpoints

<a id="sess"></a>

### Get a session with its students

`GET /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_READ`. Their names and prices are those of the day of the session.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612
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
      "id": "01a2c88e-273e-74e9-a190-decd525bd612",
      "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      },
      "grade": "PREP_3",
      "place": "CENTER",
      "center": {
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center"
      },
      "date": "2026-12-30",
      "startTime": "10:00",
      "minutes": 90,
      "status": "ENDED",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": "2026-12-30T20:04:49.111673Z",
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 1,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": "Similar triangles",
      "homework": "Workbook page 42, questions 1 to 6",
      "homeworkDue": "2027-01-03",
      "reportSentAt": "2026-12-30T20:04:49.118766Z"
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": "GREAT",
        "parentNote": "Solved both proofs alone today.",
        "paysFor": "TERM",
        "pricePerSession": 200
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
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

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

### SessionDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `session` | [SessionResponse](#sessionresponse) | no |  |
| `students` | list of [SessionStudentResponse](#sessionstudentresponse) | no |  |

### SessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `seasonId` | UUID | no |  |
| `group` | [GroupOption](#groupoption) | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes |  |
| `date` | date `2028-09-16` | no |  |
| `startTime` | text | no | when it was planned, in Egypt |
| `minutes` | number | no |  |
| `status` | `RUNNING` \| `ENDED` | no |  |
| `startedAt` | time in UTC | no |  |
| `endedAt` | time in UTC | yes |  |
| `studentCount` | number | no |  |
| `presentCount` | number | no |  |
| `lateCount` | number | no |  |
| `absentCount` | number | no |  |
| `quizTitle` | text | yes |  |
| `quizAverage` | number | yes | Out of 10, with one decimal. Null without marks |
| `greatCount` | number | no |  |
| `goodCount` | number | no |  |
| `needsCareCount` | number | no |  |
| `topic` | text | yes | What the lesson covered. Null until the report is written |
| `homework` | text | yes |  |
| `homeworkDue` | date `2028-09-16` | yes |  |
| `reportSentAt` | time in UTC | yes | When the parents first got the report. Null until then |

### SessionStudentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `attendance` | `PRESENT` \| `LATE` \| `ABSENT` | yes | Null until the teacher takes attendance |
| `note` | text | yes |  |
| `mark` | number | yes | Of the quiz, 0 to 10 |
| `behavior` | `GREAT` \| `GOOD` \| `NEEDS_CARE` | yes |  |
| `parentNote` | text | yes | The note to the parent in the report |
| `paysFor` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `pricePerSession` | number | yes |  |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
