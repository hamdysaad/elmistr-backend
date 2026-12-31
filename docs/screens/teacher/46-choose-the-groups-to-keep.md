# Choose the groups to keep

Teacher app, design screen 15.16, 15.17. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The students of the chosen groups together cannot be more than `plan.maxStudents`, and one in two groups counts once. During the 7 days the choice can be changed, and only counts after them. When `mustChooseGroups` is true the days are over: the choice counts at once and cannot be changed, so ask first. The other groups finish their paid sessions. A bigger plan opens all groups again.

## Calls

| When | Endpoints |
|---|---|
| Opens, when `canChooseGroups` is true | [`GET /api/me/teacher/plan`](#plan) |
| Keep these groups | [`PUT /api/me/teacher/plan/groups`](#plan-keep) |

## Endpoints

<a id="plan"></a>

### Get my plan

`GET /api/me/teacher/plan`

Needs `MY_SEASONS_READ`. With how many students I have, and which of my groups are open. While `limitsOn` is false nothing is refused. In the 7 days after a plan (`ended`) only adding students is refused.

#### Request

```http
GET /api/me/teacher/plan
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [TeacherPlanResponse](#teacherplanresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "limitsOn": false,
    "plan": {
      "code": "START",
      "maxStudents": 60,
      "monthlyPrice": 149,
      "seasonPrice": 1190
    },
    "period": "MONTH",
    "startDate": "2026-12-31",
    "endDate": "2027-01-30",
    "price": 149,
    "store": "GOOGLE_PLAY",
    "renews": true,
    "studentCount": 2,
    "studentsLeft": 58,
    "canOpenOldSeasons": true,
    "mustChooseGroups": false,
    "canChooseGroups": false,
    "ended": null,
    "groups": [
      {
        "id": "01a2cb1b-b616-70fd-a680-4b4fc3d77059",
        "name": "Secondary 1 English",
        "studentCount": 0,
        "status": "OPEN",
        "kept": true,
        "paidUntil": null
      },
      {
        "id": "01a2cb1b-b61d-7f70-a4a0-8ced12e0773f",
        "name": "Secondary 2 French",
        "studentCount": 0,
        "status": "OPEN",
        "kept": true,
        "paidUntil": null
      }
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="plan-keep"></a>

### Choose which groups to keep after my plan ended

`PUT /api/me/teacher/plan/groups`

Needs `MY_SEASONS_UPDATE`. Only while `canChooseGroups` is true. The groups left out finish the sessions that are paid, and can then only be read until I have a bigger plan. Until `renewUntil` the choice can be changed, and does not count yet.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `groupIds` | list of UUID | yes | at most 500 |

```http
PUT /api/me/teacher/plan/groups
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "groupIds": [
    "01a2c96a-f44d-774b-abe0-f540d5406c80"
  ]
}
```

#### Response

Status 200: `data` is [TeacherPlanResponse](#teacherplanresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "limitsOn": true,
    "plan": {
      "code": "FREE",
      "maxStudents": 3,
      "monthlyPrice": 0,
      "seasonPrice": 0
    },
    "period": null,
    "startDate": null,
    "endDate": null,
    "price": null,
    "studentCount": 3,
    "studentsLeft": 0,
    "canOpenOldSeasons": false,
    "mustChooseGroups": false,
    "canChooseGroups": false,
    "ended": null,
    "groups": [
      {
        "id": "01a2c96a-f587-7024-8e9a-45ed3edcf193",
        "name": "Prep 1 A",
        "studentCount": 0,
        "status": "READ_ONLY",
        "kept": false,
        "paidUntil": null
      },
      {
        "id": "01a2c96a-f47e-7f26-884b-d9702247e765",
        "name": "Prep 2 B",
        "studentCount": 1,
        "status": "READ_ONLY",
        "kept": false,
        "paidUntil": null
      }
    ],
    "store": null,
    "renews": false
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 409 | `PLAN_NOTHING_TO_CHOOSE` | `canChooseGroups` is false | There are no groups to choose now |
| 409 | `PLAN_TOO_MANY_KEPT` | more students in them than the plan allows | These groups have 25 students, but the plan is for up to 20 |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |

For example, status 409:

```json
{
  "success": false,
  "code": "PLAN_NOTHING_TO_CHOOSE",
  "message": "There are no groups to choose now",
  "data": null,
  "errors": {}
}
```

## Fields of the answers

### TeacherPlanResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `limitsOn` | true or false | no |  |
| `plan` | [PlanResponse](#planresponse) | no |  |
| `period` | `MONTH` \| `SEASON` | yes |  |
| `startDate` | date `2028-09-16` | yes |  |
| `endDate` | date `2028-09-16` | yes |  |
| `price` | number | yes |  |
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes |  |
| `renews` | true or false | no |  |
| `studentCount` | number | no |  |
| `studentsLeft` | number | yes |  |
| `canOpenOldSeasons` | true or false | no |  |
| `mustChooseGroups` | true or false | no |  |
| `canChooseGroups` | true or false | no |  |
| `ended` | [EndedPlanResponse](#endedplanresponse) | yes |  |
| `groups` | list of [PlanGroupResponse](#plangroupresponse) | no |  |

### PlanResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `maxStudents` | number | yes |  |
| `monthlyPrice` | number | no |  |
| `seasonPrice` | number | no |  |

### EndedPlanResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `plan` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `period` | `MONTH` \| `SEASON` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `renewUntil` | date `2028-09-16` | no |  |

### PlanGroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
| `studentCount` | number | no |  |
| `status` | `OPEN` \| `FINISHING` \| `READ_ONLY` | no |  |
| `kept` | true or false | no |  |
| `paidUntil` | date `2028-09-16` | yes |  |
