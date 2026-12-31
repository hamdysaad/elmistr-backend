# Payments of a student

Teacher app, design screen 7.8, 7.9, 8.6, 10.4 to 10.6. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet. A term or full year has a payment for every 4 weeks. When the student misses a session of it, `missed` of the next unpaid payment goes up and its `amount` goes down, to `NO_CHARGE` when nothing is left. A session missed in one session or several sessions stays, to be used later. Reminders to parents have no endpoint yet.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/bookings/{id}`](#t-booking) |
| The cash arrived | [`POST /api/me/teacher/payments/{id}/paid`](#t-paid) |
| Undo, only for cash | [`DELETE /api/me/teacher/payments/{id}/paid`](#t-undo) |
| Late: give 7 more days | [`POST /api/me/teacher/payments/{id}/more-time`](#t-more-time) |
| Late: free the seat, after `seatKeptUntil` | [`POST /api/me/teacher/payments/{id}/free-seat`](#t-free-seat) |
| End the booking, with a refund | [`POST /api/me/teacher/bookings/{id}/end`](#t-end) |

## Endpoints

<a id="t-booking"></a>

### Get a booking with its payments and refunds

`GET /api/me/teacher/bookings/{id}`

Needs `MY_EARNINGS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/bookings/01a2c984-b3b7-73be-b64a-4b79c8ae2860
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
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "WAITING",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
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
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": null,
      "lastDate": null,
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [],
    "refunds": [],
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |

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

<a id="t-paid"></a>

### Mark a payment as paid

`POST /api/me/teacher/payments/{id}/paid`

Needs `MY_EARNINGS_UPDATE`. The cash arrived. I and the time are saved with it.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/payments/01a2c984-b3ed-76ac-b445-d64e1e37f4d5/paid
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
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "CONFIRMED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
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
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 900,
      "notPaid": 2160,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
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
        "paidAt": "2026-12-31T00:34:06.977086Z",
        "markedBy": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "online": null
      },
      {
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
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
        "method": "CASH",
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
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_DUE` | it is paid, or not needed any more | This payment is already paid or is not needed any more |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-undo"></a>

### Undo that a payment is paid

`DELETE /api/me/teacher/payments/{id}/paid`

Needs `MY_EARNINGS_UPDATE`. Not after the student has left.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/payments/01a2c984-b3ed-76ac-b445-d64e1e37f4d5/paid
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
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "ACCEPTED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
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
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 0,
      "notPaid": 3060,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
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
        "status": "DUE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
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
        "method": "CASH",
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
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_PAID` | it is not marked as paid | This payment is not marked as paid |
| 409 | `PAYMENT_ONLINE` | it was paid online | This was paid online, so it cannot be undone here |
| 409 | `BOOKING_CLOSED` | it has ended | This booking is closed |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-more-time"></a>

### Give more time for a late payment

`POST /api/me/teacher/payments/{id}/more-time`

Needs `MY_EARNINGS_UPDATE`. The seat is kept for 7 days from today.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/payments/01a2c982-d4c4-74a7-b38b-eff2ec622aab/more-time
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
      "id": "01a2c982-d4be-7c04-ad72-a73a99c03939",
      "status": "ACCEPTED",
      "teacher": {
        "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
        "fullName": "Dina Rashad"
      },
      "parent": {
        "id": "01a2c982-9cd2-711e-b854-f48d81670688",
        "fullName": "Mervat Selim"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
        "fullName": "Adam Selim",
        "grade": "SEC_3"
      },
      "group": {
        "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
        "name": "Secondary 3 English"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f84-77a9-bd29-2a81d33698db",
          "day": "FRIDAY",
          "date": null,
          "startTime": "18:00",
          "minutes": 120
        }
      ],
      "length": "FULL_YEAR",
      "sessions": 31,
      "price": 260,
      "total": 8060,
      "asked": null,
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:32:04.286785Z",
      "answerBy": "2026-12-31T00:32:04.286199Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-01",
      "lastDate": "2027-07-30",
      "paid": 0,
      "notPaid": 8060,
      "late": true,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c982-d4c4-74a7-b38b-eff2ec622aab",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 1,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-01",
        "lastDate": "2027-01-22",
        "dueDate": "2026-12-28",
        "seatKeptUntil": "2027-01-07",
        "status": "LATE",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c982-d4c4-7676-9089-9df6f71bae24",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-29",
        "lastDate": "2027-02-19",
        "dueDate": "2027-01-28",
        "seatKeptUntil": "2027-02-04",
        "status": "DUE",
        "method": "CASH",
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
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_LATE` | it is not due yet, or not needed any more | This payment is not late |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-free-seat"></a>

### Free the seat of a late payment

`POST /api/me/teacher/payments/{id}/free-seat`

Needs `MY_EARNINGS_UPDATE`. Only after `seatKeptUntil`. The student leaves the group. It cannot be undone.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/payments/01a2c982-d4c4-74a7-b38b-eff2ec622aab/free-seat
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
      "id": "01a2c982-d4be-7c04-ad72-a73a99c03939",
      "status": "NOT_PAID",
      "teacher": {
        "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
        "fullName": "Dina Rashad"
      },
      "parent": {
        "id": "01a2c982-9cd2-711e-b854-f48d81670688",
        "fullName": "Mervat Selim"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
        "fullName": "Adam Selim",
        "grade": "SEC_3"
      },
      "group": {
        "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
        "name": "Secondary 3 English"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f84-77a9-bd29-2a81d33698db",
          "day": "FRIDAY",
          "date": null,
          "startTime": "18:00",
          "minutes": 120
        }
      ],
      "length": "FULL_YEAR",
      "sessions": 31,
      "price": 260,
      "total": 8060,
      "asked": null,
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:32:04.286785Z",
      "answerBy": "2026-12-31T00:32:04.286199Z",
      "closedAt": "2026-12-31T00:34:07.371687Z",
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-01",
      "lastDate": "2027-07-30",
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c982-d4c4-74a7-b38b-eff2ec622aab",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 1,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-01",
        "lastDate": "2027-01-22",
        "dueDate": "2026-12-19",
        "seatKeptUntil": "2026-12-26",
        "status": "CANCELLED",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      },
      {
        "id": "01a2c982-d4c4-7676-9089-9df6f71bae24",
        "bookingId": "01a2c982-d4be-7c04-ad72-a73a99c03939",
        "teacher": {
          "id": "01a2c982-9980-7c7e-bacb-681ff3958b00",
          "fullName": "Dina Rashad"
        },
        "parent": {
          "id": "01a2c982-9cd2-711e-b854-f48d81670688",
          "fullName": "Mervat Selim"
        },
        "student": {
          "id": "01a2c982-9cd3-7e20-9d50-6e8f1902c4c7",
          "fullName": "Adam Selim"
        },
        "group": {
          "id": "01a2c982-9f87-7414-ba0d-0b7aa405dade",
          "name": "Secondary 3 English"
        },
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 260,
        "amount": 1040,
        "firstDate": "2027-01-29",
        "lastDate": "2027-02-19",
        "dueDate": "2027-01-28",
        "seatKeptUntil": "2027-02-04",
        "status": "CANCELLED",
        "method": "CASH",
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
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this teacher | Payment not found |
| 409 | `PAYMENT_NOT_LATE` | it is not due yet, or not needed any more | This payment is not late |
| 409 | `SEAT_STILL_KEPT` | `seatKeptUntil` has not passed | The seat is still kept for this student. You can free it later |
| 409 | `BOOKING_CLOSED` | it has ended | This booking is closed |

For example, status 404:

```json
{
  "success": false,
  "code": "PAYMENT_NOT_FOUND",
  "message": "Payment not found",
  "data": null,
  "errors": {}
}
```

<a id="t-end"></a>

### End a booking

`POST /api/me/teacher/bookings/{id}/end`

Needs `MY_EARNINGS_UPDATE`. The student leaves the group. Sessions that were paid and not used become a refund, and those that were used and not paid are still to be paid. Removing the student from the group does the same. It cannot be undone.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/teacher/bookings/01a2c984-b3b7-73be-b64a-4b79c8ae2860/end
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
      "id": "01a2c984-b3b7-73be-b64a-4b79c8ae2860",
      "status": "ENDED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9d0e-7bca-890d-03304ed52d8b",
        "fullName": "Hossam Badr"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
        "fullName": "Lina Badr",
        "grade": "PREP_2"
      },
      "group": {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-9f2e-7451-ba50-aacc0d54fe42",
          "day": "SUNDAY",
          "date": null,
          "startTime": "16:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-9f2e-757c-8bea-8c093a0ffa4d",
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
      "createdAt": "2026-12-31T00:34:06.903264Z",
      "answerBy": "2027-01-01T00:34:06.903114Z",
      "closedAt": "2026-12-31T00:34:07.065495Z",
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-03",
      "lastDate": "2027-04-18",
      "paid": 900,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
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
        "id": "01a2c984-b3ed-7800-8e39-888178894ef8",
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
        "number": 2,
        "sessions": 4,
        "missed": 0,
        "price": 180,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30",
        "seatKeptUntil": "2027-02-06",
        "status": "CANCELLED",
        "method": "CASH",
        "paidAt": null,
        "markedBy": null,
        "online": null
      }
    ],
    "refunds": [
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
    "unusedSessions": 0
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |
| 409 | `BOOKING_CLOSED` | it has ended | This booking is closed |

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

## Fields of the answers

### BookingDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `booking` | [BookingResponse](#bookingresponse) | no |  |
| `payments` | list of [PaymentResponse](#paymentresponse) | no |  |
| `refunds` | list of [RefundResponse](#refundresponse) | no |  |
| `unusedSessions` | number | no | Paid sessions that the student missed and that no payment can be reduced for. They are refunded when the student leaves the group |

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

### BookingStudent

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `kind` | `USER` \| `CHILD` | no |  |
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `grade` | text | yes |  |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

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

### PaidOnline

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `cardEnding` | text | yes |  |
| `receiptNumber` | text | yes |  |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
