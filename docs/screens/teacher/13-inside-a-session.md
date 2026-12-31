# Inside a session

Teacher app, design screen 8.2 to 8.9. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet, so when it calls what is a suggestion. Work out what is done from the answer: attendance when no student has a null `attendance`, quiz when `quizAverage` is there, and the report when `reportSentAt` is there. For payment (8.6), a student with a booking has payments for several sessions: see [Payments of a student](49-payments-of-a-student.md). Moving or cancelling a planned session has none either: `DELETE` is only for one started by mistake.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/sessions/today`](#sess-today)<br>[`GET /api/me/teacher/sessions/{id}`](#sess) |
| Start | [`POST /api/me/teacher/groups/{id}/sessions`](#sess-start) |
| Save attendance (8.3) | [`PUT /api/me/teacher/sessions/{id}/attendance`](#attendance-save) |
| Save quiz marks (8.4) | [`PUT /api/me/teacher/sessions/{id}/quiz`](#quiz-save) |
| Save behavior (8.5) | [`PUT /api/me/teacher/sessions/{id}/behavior`](#behavior-save) |
| Save who did the homework | [`PUT /api/me/teacher/sessions/{id}/homework`](#homework-save) |
| End session (8.2) | [`POST /api/me/teacher/sessions/{id}/end`](#sess-end) |
| Finish and send reports (8.7). End the session first if it is still running | [`POST /api/me/teacher/sessions/{id}/end`](#sess-end)<br>[`PUT /api/me/teacher/sessions/{id}/report`](#report-save) |
| Correct something (8.8, 8.9): the same calls again | [`PUT /api/me/teacher/sessions/{id}/attendance`](#attendance-save)<br>[`PUT /api/me/teacher/sessions/{id}/quiz`](#quiz-save)<br>[`PUT /api/me/teacher/sessions/{id}/behavior`](#behavior-save)<br>[`PUT /api/me/teacher/sessions/{id}/report`](#report-save) |
| Started by mistake | [`DELETE /api/me/teacher/sessions/{id}`](#sess-cancel) |

## Endpoints

<a id="sess-today"></a>

### List my sessions of today

`GET /api/me/teacher/sessions/today`

Needs `MY_SESSIONS_READ`. Every slot of today in order of time. `session` is null until it is started. Also has a session that is still running since another day.

#### Request

```http
GET /api/me/teacher/sessions/today
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [TodaySessionResponse](#todaysessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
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
      "startTime": "10:00",
      "minutes": 90,
      "studentCount": 1,
      "session": null
    },
    {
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
      "startTime": "13:00",
      "minutes": 90,
      "studentCount": 1,
      "session": null
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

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

<a id="sess-start"></a>

### Start a session

`POST /api/me/teacher/groups/{id}/sessions`

Needs `MY_SESSIONS_UPDATE`. `startTime` is that of one of the group's slots of today. Everyone in the group is expected. Only one session can be running, and each slot can be started once a day. `SESSION_RUNNING` names the group whose session must be ended first. Only for approved teachers. Send the `startTime` that the list of today gave.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `startTime` | text | yes |  |

```http
POST /api/me/teacher/groups/01a2c88e-22b4-7641-9004-cb252208bf49/sessions
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "startTime": "10:00"
}
```

#### Response

Status 201: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c88e-2732-7ba5-91b7-a1985446a18d",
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
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.074296Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 0,
      "absentCount": 0,
      "quizTitle": null,
      "quizAverage": null,
      "greatCount": 0,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": null,
        "note": null,
        "mark": null,
        "behavior": null,
        "parentNote": null,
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
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `SESSION_NOT_TODAY` | no slot of the group starts then today | This group has no session at this time today |
| 409 | `SESSION_RUNNING` | names the group whose session must be ended first | The session of (Group name) is still running. End it first |
| 409 | `SESSION_ALREADY_HELD` | this slot was started today | This session was already held today |
| 409 | `TEACHER_NOT_ACTIVE` | an admin has not approved the teacher | This teacher is not approved yet, or is suspended |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today | You did not keep this group, so it can only be changed with a bigger plan |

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

<a id="attendance-save"></a>

### Take attendance

`PUT /api/me/teacher/sessions/{id}/attendance`

Needs `MY_SESSIONS_UPDATE`. Can be corrected as often as needed, also after the session has ended, until the season ends. Students left out are not changed. Someone who joined the group after the start is added while the session is running.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `students` | list of `StudentAttendanceRequest` | yes | at least one; at most 500 |

`StudentAttendanceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `attendance` | `PRESENT` \| `LATE` \| `ABSENT` | yes |  |
| `note` | text | no | up to 500 characters; left out removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/attendance
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "attendance": "LATE",
      "note": "Ten minutes late"
    }
  ]
}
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
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": null,
      "quizAverage": null,
      "greatCount": 0,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": null,
        "behavior": null,
        "parentNote": null,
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
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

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

<a id="quiz-save"></a>

### Save the quiz marks of a session

`PUT /api/me/teacher/sessions/{id}/quiz`

Needs `MY_SESSIONS_UPDATE`. Out of 10. Can be corrected like the attendance. Students left out are not changed, and a null `mark` removes one.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `title` | text | no | up to 100 characters; left out removes it |
| `students` | list of `StudentMarkRequest` | yes | at least one; at most 500 |

`StudentMarkRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `mark` | number | no | 0 to 10; null removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/quiz
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "title": "Similar triangles",
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "mark": 8
    }
  ]
}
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
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 0,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
    },
    "students": [
      {
        "kind": "CHILD",
        "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
        "fullName": "Laila Hazem",
        "attendance": "LATE",
        "note": "Ten minutes late",
        "mark": 8,
        "behavior": null,
        "parentNote": null,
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
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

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

<a id="homework-save"></a>

### Save who did the homework

`PUT /api/me/teacher/sessions/{id}/homework`

Needs `MY_SESSIONS_UPDATE`. Of the homework that the students had for this session. The new homework is in the report. Can be corrected like the attendance. Students left out are not changed. The answer and errors are those of [behavior](#behavior-save).

Body: `students`, each with

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | id | yes | of the user or child |
| `status` | `DONE` \| `MISSING` \| `NOT_DONE` | no | null removes it |
| `note` | text | no | up to 500 characters. The parent sees it with the report. Leaving it out removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/homework
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "students": [
    { "kind": "CHILD", "id": "01a2c88e-1f37-7c5e-9d2a-0f4b8f1f6a11", "status": "NOT_DONE", "note": "Forgot the book" }
  ]
}
```

<a id="behavior-save"></a>

### Save the behavior in a session

`PUT /api/me/teacher/sessions/{id}/behavior`

Needs `MY_SESSIONS_UPDATE`. Can be corrected like the attendance. Students left out are not changed, and a null `behavior` removes it.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `students` | list of `StudentBehaviorRequest` | yes | at least one; at most 500 |

`StudentBehaviorRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `behavior` | `GREAT` \| `GOOD` \| `NEEDS_CARE` | no | null removes it |
| `note` | text | no | up to 500 characters. The parent sees it with the report. Leaving it out removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/behavior
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "students": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "behavior": "GREAT"
    }
  ]
}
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
      "status": "RUNNING",
      "startedAt": "2026-12-30T20:04:49.085989Z",
      "endedAt": null,
      "studentCount": 1,
      "presentCount": 0,
      "lateCount": 1,
      "absentCount": 0,
      "quizTitle": "Similar triangles",
      "quizAverage": 8.0,
      "greatCount": 1,
      "goodCount": 0,
      "needsCareCount": 0,
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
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
        "parentNote": null,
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
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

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

<a id="sess-end"></a>

### End a session

`POST /api/me/teacher/sessions/{id}/end`

Needs `MY_SESSIONS_UPDATE`. Needs the attendance of every student. Everything in it can still be corrected until the season ends.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/end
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
      "topic": null,
      "homework": null,
      "homeworkDue": null,
      "reportSentAt": null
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
        "parentNote": null,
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
| 409 | `ATTENDANCE_MISSING` | a student has no attendance yet | Take the attendance of every student before you end the session |
| 409 | `SESSION_ENDED` | it has already ended | This session has already ended |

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

<a id="report-save"></a>

### Send the report of a session to the parents

`PUT /api/me/teacher/sessions/{id}/report`

Needs `MY_SESSIONS_UPDATE`. From then on each parent sees the topic, the homework, and the mark, behavior and note of their own child. Sending it again corrects it. It does not end the session, and no message is sent to the phone yet.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `topic` | text | yes | up to 200 characters; what the lesson covered |
| `homework` | text | no | up to 500 characters |
| `homeworkDue` | date `2028-09-16` | no | not before the day of the session |
| `notes` | list of `ParentNoteRequest` | no | at most 500; for the parent of one student; students left out are not changed |

`ParentNoteRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | yes |  |
| `id` | UUID | yes |  |
| `note` | text | no | up to 500 characters; up to 500 characters; null removes it |

```http
PUT /api/me/teacher/sessions/01a2c88e-273e-74e9-a190-decd525bd612/report
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "topic": "Similar triangles",
  "homework": "Workbook page 42, questions 1 to 6",
  "homeworkDue": "2027-01-03",
  "notes": [
    {
      "kind": "CHILD",
      "id": "01a2c88e-22b7-74b8-af29-18211846acb1",
      "note": "Solved both proofs alone today."
    }
  ]
}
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
| 404 | `NOT_YOUR_STUDENT` | not in this session | This is not one of your students |
| 400 | `INVALID_HOMEWORK_DATE` | it is due before the day of the session | The homework cannot be due before the day of the session |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep, and nobody in the group has paid for today; only after the session has ended | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept, and nobody in the group has paid for today; only after the session has ended | You did not keep this group, so it can only be changed with a bigger plan |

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

<a id="sess-cancel"></a>

### Cancel a session started by mistake

`DELETE /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_UPDATE`. Only while it is running. The slot can then be started again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/sessions/01a2c88e-2732-7ba5-91b7-a1985446a18d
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
| 409 | `SESSION_ENDED` | it has already ended | This session has already ended |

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

### TodaySessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `group` | [GroupOption](#groupoption) | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes |  |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `studentCount` | number | no |  |
| `session` | [SessionResponse](#sessionresponse) | yes | Null until the teacher starts it |

### SessionDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `session` | [SessionResponse](#sessionresponse) | no |  |
| `students` | list of [SessionStudentResponse](#sessionstudentresponse) | no |  |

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
