# Earnings

Teacher app, design screen 7.6, 7.7, 10.1 to 10.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet. Money only comes from bookings: a student that the teacher added without one is not counted. In the list, `from` and `to` are the days that payments are due, but in the totals the days that they were paid. A refund is `NOT_RECEIVED` when the parent says that it did not arrive; mark it again after paying. Payments with `method` `ONLINE` are marked by themselves.

## Calls

| When | Endpoints |
|---|---|
| Opens, with the first and last day of the month in `from` and `to` | [`GET /api/me/teacher/payments/totals`](#t-totals) |
| Received: with `status` `PAID` | [`GET /api/me/teacher/payments`](#t-payments) |
| Not paid: with `status` `DUE` or `LATE` | [`GET /api/me/teacher/payments`](#t-payments) |
| Refunds | [`GET /api/me/teacher/refunds`](#t-refunds) |
| Paid back, in cash or by transfer | [`POST /api/me/teacher/refunds/{id}/refunded`](#t-refunded) |

## Endpoints

<a id="t-totals"></a>

### Get my totals

`GET /api/me/teacher/payments/totals`

Needs `MY_EARNINGS_READ`. `from` and `to` only limit what was received and refunded, such as a month.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |

```http
GET /api/me/teacher/payments/totals?from=2026-12-01&to=2026-12-31
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [MoneyResponse](#moneyresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "received": 2500,
    "notPaid": 0,
    "upcoming": 5640,
    "toRefund": 900,
    "refunded": 0
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="t-payments"></a>

### List my payments

`GET /api/me/teacher/payments`

Needs `MY_EARNINGS_READ`. In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `studentId` | query | UUID | no |  |
| `status` | query | `DUE` \| `LATE` \| `PAID` \| `NO_CHARGE` \| `CANCELLED` | no |  |
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/payments?status=PAID
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [PaymentResponse](#paymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c984-b3ed-76ac-b445-d64e1e37f4d5",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "group": {
          "id": "01a2c982-9f38-72f5-8461-b62c89982832",
          "name": "Prep 2 B"
        },
        "number": 1,
        "sessions": 5,
        "missed": 0,
        "price": 180,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03",
        "seatKeptUntil": "2027-01-10",
        "status": "PAID",
        "method": "CASH",
        "paidAt": "2026-12-31T00:34:07.017855Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
      },
      {
        "id": "01a2c982-d401-7ef9-a8cb-043d87dbf4cf",
        "bookingId": "01a2c982-d3ed-771e-bdd5-44c20558eed1",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c4f-752f-8b41-e74ef1b9a37c",
          "fullName": "Nadia Kamel"
        },
        "student": {
          "id": "01a2c982-9c52-7435-a8ab-1ad874277f41",
          "fullName": "Ziad Hassan"
        },
        "group": {
          "id": "01a2c982-9ef4-7b02-bd92-04be3ed48a61",
          "name": "Prep 3 A"
        },
        "number": 1,
        "sessions": 8,
        "missed": 0,
        "price": 200,
        "amount": 1600,
        "firstDate": "2027-01-02",
        "lastDate": "2027-01-26",
        "dueDate": "2027-01-02",
        "seatKeptUntil": "2027-01-09",
        "status": "PAID",
        "method": "CASH",
        "paidAt": "2026-12-31T00:32:04.133588Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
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

<a id="t-refunds"></a>

### List what I have to give back

`GET /api/me/teacher/refunds`

Needs `MY_EARNINGS_READ`. Also what I gave back. The latest first. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `status` | query | `TO_REFUND` \| `REFUNDED` \| `NOT_RECEIVED` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/teacher/refunds?status=TO_REFUND
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [RefundResponse](#refundresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c984-b459-7656-8888-ee5683087984",
        "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
          "fullName": "Lina Badr"
        },
        "sessions": 5,
        "amount": 900,
        "status": "TO_REFUND",
        "method": null,
        "createdAt": "2026-12-31T00:34:07.065438Z",
        "refundedAt": null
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

<a id="t-refunded"></a>

### Mark a refund as paid back

`POST /api/me/teacher/refunds/{id}/refunded`

Needs `MY_EARNINGS_UPDATE`. The parent can then say that it did not arrive.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `method` | `CASH` \| `TRANSFER` | yes |  |

```http
POST /api/me/teacher/refunds/01a2c984-b459-7656-8888-ee5683087984/refunded
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "method": "CASH"
}
```

#### Response

Status 200: `data` is [RefundResponse](#refundresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c984-b459-7656-8888-ee5683087984",
    "bookingId": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
    "teacher": {
      "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
      "fullName": "Hala Mostafa"
    },
    "parent": {
      "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
      "fullName": "Hossam Badr"
    },
    "student": {
      "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
      "fullName": "Lina Badr"
    },
    "sessions": 5,
    "amount": 900,
    "status": "REFUNDED",
    "method": "CASH",
    "createdAt": "2026-12-31T00:34:07.065438Z",
    "refundedAt": "2026-12-31T00:34:07.098881Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `REFUND_NOT_FOUND` | no such refund of this teacher | Refund not found |
| 409 | `REFUND_DONE` | it is marked already | This refund is already marked as paid back |

For example, status 404:

```json
{
  "success": false,
  "code": "REFUND_NOT_FOUND",
  "message": "Refund not found",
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

### MoneyResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `received` | number | no | Between `from` and `to`, or ever |
| `notPaid` | number | no | Due today or before |
| `upcoming` | number | no | Due later |
| `toRefund` | number | no | Not refunded yet, or the parent says it did not arrive |
| `refunded` | number | no | Between `from` and `to`, or ever. It is not taken off `received` |

### PaymentResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `bookingId` | UUID | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no |  |
| `student` | [PersonOption](#personoption) | no |  |
| `group` | [GroupOption](#groupoption) | yes |  |
| `number` | number | no | Its place among the payments of the booking, from 1 |
| `sessions` | number | no |  |
| `missed` | number | no | Sessions missed before, which are taken off |
| `price` | number | no |  |
| `amount` | number | no |  |
| `firstDate` | date `2028-09-16` | no | Of the lessons it is for |
| `lastDate` | date `2028-09-16` | no |  |
| `dueDate` | date `2028-09-16` | no |  |
| `seatKeptUntil` | date `2028-09-16` | no | After it the teacher can free the seat |
| `status` | `DUE` \| `LATE` \| `PAID` \| `NO_CHARGE` \| `CANCELLED` | no |  |
| `method` | `CASH` \| `ONLINE` | no |  |
| `paidAt` | time in UTC | yes |  |
| `markedBy` | [PersonOption](#personoption) | yes | Who said that the money arrived. Null when it was paid online |
| `online` | [PaidOnline](#paidonline) | yes | Only when it was paid online |

### RefundResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `bookingId` | UUID | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no |  |
| `student` | [PersonOption](#personoption) | no |  |
| `sessions` | number | no |  |
| `amount` | number | no |  |
| `status` | `TO_REFUND` \| `REFUNDED` \| `NOT_RECEIVED` | no |  |
| `method` | `CASH` \| `TRANSFER` | yes |  |
| `createdAt` | time in UTC | no |  |
| `refundedAt` | time in UTC | yes |  |

### PersonOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### PaidOnline

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `cardEnding` | text | yes |  |
| `receiptNumber` | text | yes |  |
