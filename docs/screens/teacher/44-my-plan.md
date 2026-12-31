# My plan

Teacher app, design screen 15.1, 15.9, 15.14, 15.15, 15.18 to 15.20. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Hide everything about plans while `limitsOn` is false: nothing is refused then. `ended` is only there during the 7 days to renew (15.15). After them a group is `OPEN`, `FINISHING` until its `paidUntil` (15.18) or `READ_ONLY` (15.19). Nobody gets a message 7 days before the end (15.14): work that out from `endDate`. The payments and receipts, and renewing every month, need the app stores.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/plan`](#plan) |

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
    "studentCount": 6,
    "studentsLeft": 0,
    "canOpenOldSeasons": true,
    "mustChooseGroups": false,
    "canChooseGroups": true,
    "ended": {
      "plan": "START",
      "period": "SEASON",
      "endDate": "2026-12-28",
      "renewUntil": "2027-01-04"
    },
    "groups": [
      {
        "id": "01a2c96a-f587-7024-8e9a-45ed3edcf193",
        "name": "Prep 1 A",
        "studentCount": 0,
        "status": "OPEN",
        "kept": false,
        "paidUntil": null
      },
      {
        "id": "01a2c96a-f47e-7f26-884b-d9702247e765",
        "name": "Prep 2 B",
        "studentCount": 1,
        "status": "OPEN",
        "kept": false,
        "paidUntil": null
      }
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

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
