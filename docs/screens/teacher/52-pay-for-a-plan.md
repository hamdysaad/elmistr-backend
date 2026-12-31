# Pay for a plan

Teacher app, design screen 15.5 to 15.8, 15.10, 15.12, 15.13. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet. When `stores` does not have the store of the phone, only an admin can give a plan. Give `accountToken` to the store when buying. After buying, send its `token` with the `productId`. `started` is 15.8 or 15.13. `WAITING` is 15.6: the plan starts by itself when the money comes. When the store itself says that it failed, show 15.7 and send nothing. With `needsReview`, it was paid but the plan could not start, and an admin looks at it. For a bigger month on Google Play, start the purchase as a replacement of the old one, and charge the difference at once.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/plan/stores`](#plan-stores) |
| The store says that it is bought or waiting | [`POST /api/me/teacher/plan/purchases`](#plan-buy) |
| Check again (15.6), or restore purchases | [`POST /api/me/teacher/plan/purchases`](#plan-buy) |
| Receipt (15.10) | [`GET /api/me/teacher/plan/payments`](#plan-payments) |

## Endpoints

<a id="plan-stores"></a>

### See where I can buy a plan

`GET /api/me/teacher/plan/stores`

Needs `MY_SEASONS_READ`.

#### Request

```http
GET /api/me/teacher/plan/stores
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BuyingResponse](#buyingresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "stores": [
      "GOOGLE_PLAY",
      "APP_STORE"
    ],
    "accountToken": "01a2cb1b-af20-7c66-9929-4ae93dd575db"
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="plan-buy"></a>

### Say that I bought a plan in a store

`POST /api/me/teacher/plan/purchases`

Needs `MY_SEASONS_UPDATE`. The backend asks the store, and only then starts the plan. It can be sent again at any time, to look again or to restore a purchase. On Google Play the backend also acknowledges or consumes the purchase, so the app must not do that. In the App Store the app finishes the transaction after this answer. This example is put together, because it needs a real purchase.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `store` | `GOOGLE_PLAY` \| `APP_STORE` | yes |  |
| `productId` | text | yes | up to 100 characters |
| `token` | text | yes | up to 500 characters; From the store: the `purchaseToken` of Google Play, or the transaction ID of the App Store |

```http
POST /api/me/teacher/plan/purchases
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "store": "GOOGLE_PLAY",
  "productId": "start_month",
  "token": "kdjcpfmgflmhoaajbfhhhhfn.AO-J1Oy..."
}
```

#### Response

Status 200: `data` is [ConfirmedPurchaseResponse](#confirmedpurchaseresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "status": "PAID",
    "started": true,
    "needsReview": false,
    "plan": {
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
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | `productId` is not one of ours | Some fields are not valid |
| 404 | `STORE_PURCHASE_NOT_FOUND` | the store does not know the `token` | The store does not know this purchase |
| 409 | `STORE_PURCHASE_TAKEN` | it belongs to another account | This purchase belongs to another account |
| 409 | `STORE_TEST_PURCHASE` | test purchases are switched off in the dashboard | This is a test purchase, which does not count here |
| 503 | `STORE_UNAVAILABLE` | the store is off, or does not answer: send it again later | The store cannot be reached right now. If you have paid, your plan starts by itself later |

For example, status 400:

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are not valid",
  "data": null,
  "errors": {}
}
```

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

### BuyingResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `stores` | list of `GOOGLE_PLAY` \| `APP_STORE` | no | Where plans can be bought now. Empty means that only an admin can give one |
| `accountToken` | UUID | no | Give this to the store when buying: as `obfuscatedAccountId` to Google Play, and as `appAccountToken` to the App Store. The purchase is then known as this teacher's, also when the app closes too early |

### ConfirmedPurchaseResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `status` | `WAITING` \| `PAID` \| `ENDED` \| `REFUNDED` \| `FAILED` | no | `WAITING`: the store has no money yet, and the plan starts by itself when it comes. `FAILED`: it never came |
| `started` | true or false | no | Whether it gave the teacher a plan |
| `needsReview` | true or false | no | It was paid, but the plan could not be started, for example without a season. An admin looks at it |
| `plan` | [TeacherPlanResponse](#teacherplanresponse) | no |  |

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
