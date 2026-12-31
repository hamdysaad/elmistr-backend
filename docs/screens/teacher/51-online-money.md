# Online money

Teacher app, design screen 16.4. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet. It shows what parents paid. The payment company does not tell this backend its fee, or when it sends the money, so "on the way" and "received" cannot be shown yet.

## Calls

| When | Endpoints |
|---|---|
| Opens, or scrolls | [`GET /api/me/teacher/ways-to-pay`](#t-ways)<br>[`GET /api/me/teacher/online-payments`](#t-online) |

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

<a id="t-online"></a>

### List what parents paid me online

`GET /api/me/teacher/online-payments`

Needs `MY_EARNINGS_READ`. The latest first. `amount` is what the parent paid: the payment company takes its fee from it and sends the rest. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/online-payments
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [OnlinePaymentRow](#onlinepaymentrow).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "payment": {
          "id": "395bd701-6d96-49f0-8474-7682542ea66c",
          "paymentId": "01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8",
          "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
          "way": "CARD",
          "amount": 900,
          "status": "PAID",
          "checkoutUrl": null,
          "expiresAt": "2026-12-31T02:08:01.660355Z",
          "paidAt": "2026-12-31T01:08:01.733985Z",
          "cardEnding": "2346",
          "receiptNumber": "901501512",
          "needsReview": false
        },
        "teacher": {
          "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c9a2-aff6-7435-89e0-442a43819d0a",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
          "fullName": "Lina Badr"
        },
        "gateway": "PAYMOB"
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 1,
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

### WaysToPayResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `cash` | true or false | no | At least one of these two is true |
| `online` | true or false | no | Whether parents can pay online now. It needs a checked account, and a payment company that is switched on |
| `wantsOnline` | true or false | no | Whether the teacher wants online payments |
| `account` | [PayoutAccountResponse](#payoutaccountresponse) | yes | Null until one was sent |

### OnlinePaymentRow

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `payment` | [OnlinePaymentResponse](#onlinepaymentresponse) | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no |  |
| `student` | [PersonOption](#personoption) | no |  |
| `gateway` | `PAYMOB` | yes |  |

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

### OnlinePaymentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `paymentId` | UUID | no |  |
| `bookingId` | UUID | no |  |
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `amount` | number | no |  |
| `status` | `PENDING` \| `PAID` \| `FAILED` \| `EXPIRED` | no | Only `PAID` when the payment company has said so. The page it sends the browser to at the end proves nothing |
| `checkoutUrl` | text | yes | The page to pay on, while it is `PENDING` |
| `expiresAt` | time in UTC | no |  |
| `paidAt` | time in UTC | yes |  |
| `cardEnding` | text | yes | The last four digits of the card |
| `receiptNumber` | text | yes | The number of the payment company, to show as the receipt number |
| `needsReview` | true or false | no | It was paid too late or twice. The money goes back to the parent |

### PersonOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
