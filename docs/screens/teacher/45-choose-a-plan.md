# Choose a plan

Teacher app, design screen 3.11, 15.2 to 15.4, 15.11, 15.12. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Also shown after `PLAN_FULL`. `monthlyDue` and `seasonDue` are what is left to pay: only the difference to a `bigger` plan for the same period. Offer the current plan for renewing, and no smaller one. `monthProduct` and `seasonProduct` are what to buy in the store. Null means that it cannot be bought now: for a season, the teacher has no season to pay for, or a month still renews and has to be cancelled in the store first. Show the price that the store gives for the product.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/plan`](#plan)<br>[`GET /api/me/teacher/plans`](#plans) |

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

<a id="plans"></a>

### List the plans I can choose

`GET /api/me/teacher/plans`

Needs `MY_SEASONS_READ`. From the smallest to the biggest, with what is left to pay for each, and which product to buy in the store. Show the price of the store itself: for a bigger plan in the middle of a month, only the store knows it. Never the free plan.

#### Request

```http
GET /api/me/teacher/plans
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [PlanChoiceResponse](#planchoiceresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "code": "START",
      "maxStudents": 60,
      "monthlyPrice": 149,
      "seasonPrice": 1190,
      "seasonSaving": 2,
      "monthlyDue": 149,
      "seasonDue": 1190,
      "bigger": true,
      "monthProduct": "start_month",
      "seasonProduct": "start_season"
    },
    {
      "code": "PLUS",
      "maxStudents": 150,
      "monthlyPrice": 249,
      "seasonPrice": 1990,
      "seasonSaving": 2,
      "monthlyDue": 249,
      "seasonDue": 1990,
      "bigger": true,
      "monthProduct": "plus_month",
      "seasonProduct": "plus_season"
    }
  ],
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
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes |  |
| `renews` | true or false | no |  |
| `studentCount` | number | no |  |
| `studentsLeft` | number | yes |  |
| `canOpenOldSeasons` | true or false | no |  |
| `mustChooseGroups` | true or false | no |  |
| `canChooseGroups` | true or false | no |  |
| `ended` | [EndedPlanResponse](#endedplanresponse) | yes |  |
| `groups` | list of [PlanGroupResponse](#plangroupresponse) | no |  |

### PlanChoiceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `maxStudents` | number | yes |  |
| `monthlyPrice` | number | no |  |
| `seasonPrice` | number | no |  |
| `seasonSaving` | number | yes |  |
| `monthlyDue` | number | no |  |
| `seasonDue` | number | no |  |
| `bigger` | true or false | no |  |
| `monthProduct` | text | yes |  |
| `seasonProduct` | text | yes |  |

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
