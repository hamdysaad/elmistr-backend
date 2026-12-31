# Pay online

Parent app, design screen 4.7, 4.8, 4.14, 4.15, 9.7. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Open `checkoutUrl` in a browser. The page that it ends on proves nothing: only `PAID` does. A refused card leaves it `PENDING`, because the page can be used again. `STORE` gives a code on that page to pay in a store within 2 days, and never after `payBy`. With `needsReview`, the money came too late or twice, and goes back to the parent.

## Calls

| When | Endpoints |
|---|---|
| Opens: the ways to choose from | [`GET /api/me/payments/ways`](#pay-ways)<br>[`GET /api/me/bookings/{id}`](#bk) |
| Pay | [`POST /api/me/payments/{id}/online`](#pay-online) |
| The browser reached `/payment-done`, or was closed: ask until it is not `PENDING` | [`GET /api/me/online-payments/{id}`](#pay-status) |
| Payment done | [`GET /api/me/bookings/{id}`](#bk) |

## Endpoints

<a id="pay-ways"></a>

### List the ways to pay online

`GET /api/me/payments/ways`

Needs `MY_BOOKINGS_READ`. Empty when nobody can pay online now.

#### Request

```http
GET /api/me/payments/ways
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of `CARD`, `WALLET` and `STORE`.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    "CARD",
    "WALLET"
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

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

<a id="pay-online"></a>

### Pay a payment online

`POST /api/me/payments/{id}/online`

Needs `MY_BOOKINGS_UPDATE`. Open `checkoutUrl` in a browser. When it reaches `/payment-done`, close the browser and ask for this online payment again until it is not `PENDING`. Also for a booking that began in cash, when the teacher takes online payments. Asking again gives the same page while it still works.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | yes |  |

```http
POST /api/me/payments/01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8/online
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "way": "CARD"
}
```

#### Response

Status 201: `data` is [OnlinePaymentResponse](#onlinepaymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "395bd701-6d96-49f0-8474-7682542ea66c",
    "paymentId": "01a2c9a3-bf08-7f22-8bc3-15f89cc00ec8",
    "bookingId": "01a2c9a3-bec8-7218-82d8-f5f91da0eaf8",
    "way": "CARD",
    "amount": 900,
    "status": "PENDING",
    "checkoutUrl": "https://accept.paymob.com/unifiedcheckout/?publicKey=egy_pk_test_x&clientSecret=egy_csk_test_x",
    "expiresAt": "2026-12-31T02:08:01.660355Z",
    "paidAt": null,
    "cardEnding": null,
    "receiptNumber": null,
    "needsReview": false
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such payment of this user | Payment not found |
| 409 | `PAYMENT_NOT_DUE` | it is paid, or not needed any more | This payment is already paid or is not needed any more |
| 409 | `BOOKING_CLOSED` | `payBy` has passed | This booking is closed |
| 409 | `PAYMENT_WAY_OFF` | the teacher cannot be paid online now | This teacher cannot be paid in this way now. Please choose another |
| 409 | `PAYMENT_NEEDS_PHONE` | the account has no phone number | Add a mobile number to your account first, the payment company asks for it |
| 503 | `PAYMENT_UNAVAILABLE` | this way is off, or the payment company does not answer | Paying online does not work right now. Try again later, or pay in cash |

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

<a id="pay-status"></a>

### Get an online payment

`GET /api/me/online-payments/{id}`

Needs `MY_BOOKINGS_READ`. A card that was refused leaves it `PENDING`, because the page can be used again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/online-payments/395bd701-6d96-49f0-8474-7682542ea66c
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [OnlinePaymentResponse](#onlinepaymentresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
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
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `PAYMENT_NOT_FOUND` | no such online payment of this user | Payment not found |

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

## Fields of the answers

### BookingDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `booking` | [BookingResponse](#bookingresponse) | no |  |
| `payments` | list of [PaymentResponse](#paymentresponse) | no |  |
| `refunds` | list of [RefundResponse](#refundresponse) | no |  |
| `unusedSessions` | number | no | Paid sessions that the student missed and that no payment can be reduced for. They are refunded when the student leaves the group |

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
