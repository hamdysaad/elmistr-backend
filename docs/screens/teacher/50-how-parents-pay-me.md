# How parents pay me

Teacher app, design screen 16.1 to 16.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet. `account` is null until one was sent. `CHECKING` is 16.3, and `REJECTED` has a `rejectReason`: send it again. Parents can pay online when `online` is true. After a new account is sent they can only pay in cash until it is checked. The fee of the payment company in the example (16.1) has no endpoint.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/ways-to-pay`](#t-ways) |
| Turns cash or online on or off | [`PUT /api/me/teacher/ways-to-pay`](#t-ways-save) |
| Send for checking (16.2) | [`PUT /api/me/teacher/payout-account`](#t-payout) |

## Endpoints

<a id="t-ways"></a>

### See how parents can pay me

`GET /api/me/teacher/ways-to-pay`

Needs `MY_EARNINGS_READ`.

#### Request

```http
GET /api/me/teacher/ways-to-pay
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [WaysToPayResponse](#waystopayresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "cash": true,
    "online": true,
    "wantsOnline": true,
    "account": {
      "kind": "WALLET",
      "ending": "0001",
      "holderName": "Hala Mostafa",
      "status": "CHECKED",
      "rejectReason": null,
      "sentAt": "2026-12-31T01:08:01.204071Z",
      "checkedAt": "2026-12-31T01:08:01.227987Z"
    }
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="t-ways-save"></a>

### Choose how parents can pay me

`PUT /api/me/teacher/ways-to-pay`

Needs `MY_EARNINGS_UPDATE`. At least one must stay on, and `online` needs a checked account. Bookings that were made already stay as they are.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `cash` | true or false | yes |  |
| `online` | true or false | yes |  |

```http
PUT /api/me/teacher/ways-to-pay
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "cash": true,
  "online": true
}
```

#### Response

Status 200: `data` is [WaysToPayResponse](#waystopayresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "cash": true,
    "online": true,
    "wantsOnline": true,
    "account": {
      "kind": "WALLET",
      "ending": "0001",
      "holderName": "Hala Mostafa",
      "status": "CHECKED",
      "rejectReason": null,
      "sentAt": "2026-12-31T01:08:01.204071Z",
      "checkedAt": "2026-12-31T01:08:01.227987Z"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | both are off | Some fields are not valid |
| 409 | `PAYOUT_ACCOUNT_NOT_CHECKED` | `online` is true before the account is `CHECKED` | Parents can only pay online after your account is checked |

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

<a id="t-payout"></a>

### Send the account that gets my online money

`PUT /api/me/teacher/payout-account`

Needs `MY_EARNINGS_UPDATE`. An admin registers it with the payment company first. After a change it is checked again, and parents can only pay in cash until then. The whole number never comes back, only its last four digits.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `kind` | `WALLET` \| `BANK` | yes |  |
| `number` | text | yes | up to 60 characters; The mobile number of a wallet, or the IBAN of a bank account in Egypt |
| `holderName` | text | yes | up to 160 characters; As it is on the national ID of the teacher |

```http
PUT /api/me/teacher/payout-account
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "kind": "WALLET",
  "number": "01000000001",
  "holderName": "Hala Mostafa"
}
```

#### Response

Status 200: `data` is [WaysToPayResponse](#waystopayresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "cash": true,
    "online": false,
    "wantsOnline": true,
    "account": {
      "kind": "WALLET",
      "ending": "0001",
      "holderName": "Hala Mostafa",
      "status": "CHECKING",
      "rejectReason": null,
      "sentAt": "2026-12-31T01:08:01.204071Z",
      "checkedAt": null
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_WALLET` | not an Egyptian mobile number | Enter the Egyptian mobile number of the wallet |
| 400 | `INVALID_IBAN` | not an Egyptian IBAN, or a digit is wrong | Enter the IBAN of an Egyptian bank account: EG and 27 digits |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_WALLET",
  "message": "Enter the Egyptian mobile number of the wallet",
  "data": null,
  "errors": {}
}
```

## Fields of the answers

### WaysToPayResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `cash` | true or false | no | At least one of these two is true |
| `online` | true or false | no | Whether parents can pay online now. It needs a checked account, and a payment company that is switched on |
| `wantsOnline` | true or false | no | Whether the teacher wants online payments |
| `account` | [PayoutAccountResponse](#payoutaccountresponse) | yes | Null until one was sent |

### PayoutAccountResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `WALLET` \| `BANK` | no |  |
| `ending` | text | no | The last four digits. The whole number is never sent back to the app |
| `holderName` | text | no |  |
| `status` | `CHECKING` \| `CHECKED` \| `REJECTED` | no |  |
| `rejectReason` | text | yes |  |
| `sentAt` | time in UTC | no |  |
| `checkedAt` | time in UTC | yes |  |
