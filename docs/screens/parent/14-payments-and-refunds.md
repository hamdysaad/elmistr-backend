# Payments and refunds

Parent app, design screen 5.3, 7.3, 7.4, 9.1, 9.6, 9.8. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Only the teacher can mark a payment. `LATE` payments show until when the seat is kept in `seatKeptUntil` (9.8). `missed` sessions are already taken off `amount`. A receipt (9.2) is a payment with `status` `PAID`; `online` has the card and the receipt number. Cash has no receipt number.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/payments/totals`](#totals)<br>[`GET /api/me/payments`](#payments)<br>[`GET /api/me/refunds`](#refunds) |
| Payments of one child: with `studentId` | [`GET /api/me/payments`](#payments) |
| Payment 2 of 4 (9.6) | [`GET /api/me/bookings/{id}`](#bk) |
| The refund arrived, or not (7.3, 7.4) | [`PUT /api/me/refunds/{id}`](#refund-answer) |

## Endpoints

<a id="totals"></a>

### Get my totals

`GET /api/me/payments/totals`

Needs `MY_BOOKINGS_READ`. `received` is what I paid. `from` and `to` only limit what was paid and refunded.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |

```http
GET /api/me/payments/totals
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
    "received": 1120,
    "notPaid": 0,
    "upcoming": 3360,
    "toRefund": 0,
    "refunded": 0
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="payments"></a>

### List my payments

`GET /api/me/payments`

Needs `MY_BOOKINGS_READ`. In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `studentId` | query | UUID | no |  |
| `status` | query | `DUE` \| `LATE` \| `PAID` \| `NO_CHARGE` \| `CANCELLED` | no |  |
| `from` | query | date `2028-09-16` | no |  |
| `to` | query | date `2028-09-16` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/payments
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
        "id": "01a2c982-d453-7041-8d36-d23d31636222",
        "bookingId": "01a2c982-d44c-7eb4-97e4-000ff9a344c4",
        "teacher": {
          "id": "01a2c982-98ec-7ced-aba0-0331ab9b2f08",
          "fullName": "طارق فؤاد"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c91-793b-9107-40bd232ab1e7",
          "fullName": "يوسف خالد"
        },
        "group": {
          "id": "01a2c982-9f75-7441-b013-4ed9bb51438b",
          "name": "سادسة ابتدائي"
        },
        "number": 4,
        "sessions": 8,
        "missed": 0,
        "price": 140,
        "amount": 1120,
        "firstDate": "2027-03-25",
        "lastDate": "2027-04-19",
        "dueDate": "2027-03-24",
        "seatKeptUntil": "2027-03-31",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c982-d452-7f81-945f-8ee83cba38f1",
        "bookingId": "01a2c982-d44c-7eb4-97e4-000ff9a344c4",
        "teacher": {
          "id": "01a2c982-98ec-7ced-aba0-0331ab9b2f08",
          "fullName": "طارق فؤاد"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c91-793b-9107-40bd232ab1e7",
          "fullName": "يوسف خالد"
        },
        "group": {
          "id": "01a2c982-9f75-7441-b013-4ed9bb51438b",
          "name": "سادسة ابتدائي"
        },
        "number": 3,
        "sessions": 8,
        "missed": 0,
        "price": 140,
        "amount": 1120,
        "firstDate": "2027-02-25",
        "lastDate": "2027-03-22",
        "dueDate": "2027-02-24",
        "seatKeptUntil": "2027-03-03",
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalItems": 5,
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

<a id="refunds"></a>

### List my refunds

`GET /api/me/refunds`

Needs `MY_BOOKINGS_READ`. The latest first. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `status` | query | `TO_REFUND` \| `REFUNDED` \| `NOT_RECEIVED` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/refunds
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
        "status": "NOT_RECEIVED",
        "method": "CASH",
        "createdAt": "2026-12-31T00:34:07.065438Z",
        "refundedAt": "2026-12-31T00:34:07.098881Z"
      },
      {
        "id": "01a2c982-d5e5-7fdf-96dc-8a49255c7c44",
        "bookingId": "01a2c982-d543-7445-a5dd-22d675673a2a",
        "teacher": {
          "id": "01a2c982-98ec-7ced-aba0-0331ab9b2f08",
          "fullName": "طارق فؤاد"
        },
        "parent": {
          "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
          "fullName": "Hossam Badr"
        },
        "student": {
          "id": "01a2c982-9d12-74d0-aee4-6f120d3e57df",
          "fullName": "Fares Badr"
        },
        "sessions": 20,
        "amount": 2000,
        "status": "TO_REFUND",
        "method": null,
        "createdAt": "2026-12-31T00:32:04.582057Z",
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

<a id="bk"></a>

### Get one of my bookings with its payments and refunds

`GET /api/me/bookings/{id}`

Needs `MY_BOOKINGS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/bookings/01a2c9a3-bec8-7218-82d8-f5f91da0eaf8
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
      "status": "CONFIRMED",
      "teacher": {
        "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c9a2-aff6-7435-89e0-442a43819d0a",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c9a2-b210-7fce-8a78-8133e522ccec",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c9a2-b211-70d9-a87d-c850b58dc400",
          "day": "MONDAY",
          "date": "2027-01-04",
          "startTime": "16:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 17,
      "price": 180,
      "total": 3060,
      "asked": null,
      "address": null,
      "note": "She is shy at first.",
      "createdAt": "2026-12-31T01:08:01.352182Z",
      "answerBy": "2027-01-01T01:08:01.351869Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 900,
      "notPaid": 2160,
      "late": false,
      "payWith": "ONLINE",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8",
        "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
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
        "group": {
          "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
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
        "method": "ONLINE",
        "paidAt": "2026-12-31T01:08:01.733985Z",
        "markedBy": null,
        "online": {
          "way": "CARD",
          "cardEnding": "2346",
          "receiptNumber": "901501512"
        }
      },
      {
        "id": "01a2c9a3-bf09-727e-a62c-379c18ca78c9",
        "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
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
        "group": {
          "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
          "name": "Prep 2 B"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 180,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30",
        "seatKeptUntil": "2027-02-06",
        "status": "DUE",
        "method": "ONLINE",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this user | Booking not found |

For example, status 404:

```json
{
  "success": false,
  "code": "BOOKING_NOT_FOUND",
  "message": "Booking not found",
  "data": null,
  "errors": {}
}
```

<a id="refund-answer"></a>

### Say whether a refund arrived

`PUT /api/me/refunds/{id}`

Needs `MY_BOOKINGS_UPDATE`. Only after the teacher marked it as paid back. With `received` false the teacher sees that it did not arrive, and with true it is settled.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `received` | true or false | yes |  |

```http
PUT /api/me/refunds/01a2c984-b459-7656-8888-ee5683087984
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "received": false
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
    "status": "NOT_RECEIVED",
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
| 404 | `REFUND_NOT_FOUND` | no such refund of this user | Refund not found |
| 409 | `REFUND_NOT_DONE` | the teacher has not marked it yet | The teacher has not marked this refund as paid back yet |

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

### BookingDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `booking` | [BookingResponse](#bookingresponse) | no |  |
| `payments` | list of [PaymentResponse](#paymentresponse) | no |  |
| `refunds` | list of [RefundResponse](#refundresponse) | no |  |
| `unusedSessions` | number | no | Paid sessions that the student missed and that no payment can be reduced for. They are refunded when the student leaves the group |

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

### BookingResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `status` | text | no |  |
| `teacher` | [PersonOption](#personoption) | no |  |
| `parent` | [PersonOption](#personoption) | no | Who asked and pays. The same person as the student when that is a `USER` |
| `student` | [BookingStudent](#bookingstudent) | no |  |
| `group` | [GroupOption](#groupoption) | yes | Null while the teacher has not chosen one |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no | Of the group, or those that were asked for |
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | no |  |
| `sessions` | number | no |  |
| `price` | number | no | Of one session |
| `total` | number | no |  |
| `asked` | [AskedFor](#askedfor) | yes | Only when the teacher offered something else |
| `address` | text | yes | The teacher's home or another place. Parents get it after the first payment, and it is null until then |
| `note` | text | yes |  |
| `createdAt` | time in UTC | no |  |
| `answerBy` | time in UTC | no | Until when the teacher can answer while it is `WAITING`, or the parent while it is `OFFERED` |
| `closedAt` | time in UTC | yes |  |
| `declineReason` | `FULL` \| `TOO_FAR` \| `OTHER_GRADE` \| `NO_NEW_STUDENTS` \| `OTHER` | yes |  |
| `message` | text | yes |  |
| `suggestedGroup` | [BookableGroup](#bookablegroup) | yes | What the teacher suggested when declining |
| `firstDate` | date `2028-09-16` | yes | Of the lessons. Null until it is accepted |
| `lastDate` | date `2028-09-16` | yes |  |
| `paid` | number | no |  |
| `notPaid` | number | no | What is still to be paid, also later |
| `late` | true or false | no | The next payment is late |
| `payWith` | `CASH` \| `ONLINE` | no |  |
| `payBy` | time in UTC | yes | Until when the first payment must be made, or the seat is free again. Only for `ONLINE` while it is `ACCEPTED` |

### BookingStudent

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes |  |

### SlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |

### AskedFor

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `sessions` | number | no |  |
| `price` | number | no |  |
| `total` | number | no |  |

### BookableGroup

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `seatsLeft` | number | no |  |
| `endDate` | date `2028-09-16` | no | Of its season |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
