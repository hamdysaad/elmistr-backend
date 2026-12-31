# My plan

Teacher app, design screen 15.1, 15.9, 15.14, 15.15, 15.18 to 15.20. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Hide everything about plans while `limitsOn` is false: nothing is refused then. `ended` is only there during the 7 days to renew (15.15). After them a group is `OPEN`, `FINISHING` until its `paidUntil` (15.18) or `READ_ONLY` (15.19). Nobody gets a message 7 days before the end (15.14): work that out from `endDate`. When `renews` is true, `endDate` is the day that it renews (15.20). "Cancel or change the card" opens the subscriptions in the store of `store`: the backend cannot cancel it. After a plan ended, an admin can also renew it for cash. Among the payments, `store` and `orderId` are null for cash.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/plan`](#plan) |
| The payments under it | [`GET /api/me/teacher/plan/payments`](#plan-payments) |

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

<a id="plan-payments"></a>

### List what I paid for my plans

`GET /api/me/teacher/plan/payments`

Needs `MY_SEASONS_READ`. The latest first. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/plan/payments
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [PlanPaymentResponse](#planpaymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2cb1b-ee89-70e5-9a67-2bc8ad9f5b42",
        "store": "GOOGLE_PLAY",
        "plan": "START",
        "period": "MONTH",
        "amount": 149.0,
        "currency": "EGP",
        "paidAt": "2026-12-31T07:58:55Z",
        "orderId": "TEST-0001",
        "refundedAt": null
      },
      {
        "id": "01a2cb35-9937-70f1-9a30-09c23649b750",
        "store": null,
        "plan": "START",
        "period": "MONTH",
        "amount": 149.0,
        "currency": "EGP",
        "paidAt": "2026-12-31T08:26:57.206903Z",
        "orderId": null,
        "refundedAt": null
      }
    ],
    "page": 0,
    "size": 20,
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

### Page

| Field | Type | Notes |
|---|---|---|
| `items` | list | in order |
| `page` | number | starts at 0 |
| `size` | number | up to 100 |
| `totalItems` | number | |
| `totalPages` | number | there is more while `page + 1 < totalPages` |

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

### PlanPaymentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes | Null when it was paid to an admin in cash |
| `plan` | `FREE` \| `START` \| `PLUS` \| `PRO` \| `MAX` | no |  |
| `period` | `MONTH` \| `SEASON` | no |  |
| `amount` | number | yes | What the store took. Null when it does not tell |
| `currency` | text | yes | Such as `EGP` |
| `paidAt` | time in UTC | no |  |
| `orderId` | text | yes | The number of the order at the store. Null for cash |
| `refundedAt` | time in UTC | yes |  |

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
