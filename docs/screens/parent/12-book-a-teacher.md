# Book a teacher

Parent app, design screen 4.1 to 4.4, 4.9, 4.10. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The id of a teacher comes from [Find a teacher](16-find-a-teacher.md), or from the teachers that the family already has (`GET /api/me/memberships`, or that of a child). Send `groupId` for a group, or one or two `slotIds` with a `place` for free times. `length` is `ONE_SESSION`, `SEVERAL_SESSIONS` (2 to 15), `TERM` (16 weeks) or `FULL_YEAR` (32 weeks). `payWith` is one of those in the options (4.2). The dates in the price are as if the teacher accepts today.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/bookings/options/{teacherId}`](#bk-options) |
| After each choice: the price and the payments | [`POST /api/me/bookings/quote`](#bk-quote) |
| Send request | [`POST /api/me/bookings`](#bk-new) |

## Endpoints

<a id="bk-options"></a>

### See what a teacher offers

`GET /api/me/bookings/options/{teacherId}`

Needs `MY_BOOKINGS_READ`. The groups for the grade of the student, the free times and the prices. Without `childId` I am the student.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `teacherId` | path | UUID | yes |  |
| `childId` | query | UUID | no |  |

```http
GET /api/me/bookings/options/01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b?childId=01a2c9a2-aff8-7558-9f19-8cc9987bf3e0
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [BookingOptionsResponse](#bookingoptionsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "teacher": {
      "id": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
      "fullName": "Hala Mostafa"
    },
    "takingNewStudents": true,
    "groups": [
      {
        "id": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c9a2-b03a-74fd-a768-f5298ecb3c47",
          "name": "سنتر النور"
        },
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
        "seatsLeft": 9,
        "endDate": "2027-05-31"
      },
      {
        "id": "01a2c9a2-b2e0-7add-a580-b10581810a9b",
        "name": "Prep 2 Exam revision",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c9a2-aa23-7991-a822-193f91d8cbe0",
          "name": "Nile Learning Center"
        },
        "slots": [
          {
            "id": "01a2c9a2-b2dd-7c8f-84d6-6ab41d4983a5",
            "day": "FRIDAY",
            "date": "2027-01-01",
            "startTime": "18:00",
            "minutes": 90
          },
          {
            "id": "01a2c9a2-b2dd-7d64-96c6-a7e50cc3d481",
            "day": "FRIDAY",
            "date": "2027-01-08",
            "startTime": "18:00",
            "minutes": 90
          }
        ],
        "seatsLeft": 29,
        "endDate": "2027-05-31"
      }
    ],
    "freeSlots": [
      {
        "slot": {
          "id": "01a2c9a2-b358-747e-8d34-07346462ab5d",
          "day": "SUNDAY",
          "date": null,
          "startTime": "08:00",
          "minutes": 90
        },
        "seasonId": "01a2c9a2-b1c3-7f22-8a97-5a557bf60584",
        "endDate": "2027-05-31"
      },
      {
        "slot": {
          "id": "01a2c9a2-b358-7595-80df-b8d4d177b2f9",
          "day": "THURSDAY",
          "date": null,
          "startTime": "08:00",
          "minutes": 90
        },
        "seasonId": "01a2c9a2-b1c3-7f22-8a97-5a557bf60584",
        "endDate": "2027-05-31"
      }
    ],
    "prices": [
      {
        "grade": "PREP_2",
        "place": "CENTER",
        "oneSession": 200,
        "severalSessions": 190,
        "term": 180,
        "fullYear": 170
      },
      {
        "grade": "PREP_2",
        "place": "STUDENT_HOME",
        "oneSession": 250,
        "severalSessions": 240,
        "term": 230,
        "fullYear": 220
      }
    ],
    "payWith": [
      "CASH",
      "ONLINE"
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

<a id="bk-quote"></a>

### See what a booking would cost

`POST /api/me/bookings/quote`

Needs `MY_BOOKINGS_READ`. Saves nothing. Gives the same errors as sending it. The dates are as if it started tomorrow.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `teacherId` | UUID | yes |  |
| `childId` | UUID | no | Null when I am the student |
| `groupId` | UUID | no | One of the groups in the options. The student comes to all of its lessons |
| `slotIds` | list of UUID | no | at least one; at most 2; One or two of the free times in the options, for which the teacher then makes a group |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only with `slotIds` |
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | yes |  |
| `sessions` | number | no | Only for `SEVERAL_SESSIONS`, and needed then |
| `note` | text | no | up to 500 characters |
| `payWith` | `CASH` \| `ONLINE` | no | One of `payWith` in the options. Left out means `CASH` |

```http
POST /api/me/bookings/quote
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "teacherId": "01a2c982-9825-7b16-9af1-61ed26afb690",
  "childId": "01a2c982-9d10-7737-bd6c-4d7da05a777a",
  "groupId": "01a2c982-9f38-72f5-8461-b62c89982832",
  "length": "TERM",
  "note": "She is shy at first."
}
```

#### Response

Status 200: `data` is [BookingQuoteResponse](#bookingquoteresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "sessions": 17,
    "price": 180,
    "total": 3060,
    "payments": [
      {
        "number": 1,
        "sessions": 5,
        "amount": 900,
        "firstDate": "2027-01-03",
        "lastDate": "2027-01-24",
        "dueDate": "2027-01-03"
      },
      {
        "number": 2,
        "sessions": 4,
        "amount": 720,
        "firstDate": "2027-01-31",
        "lastDate": "2027-02-21",
        "dueDate": "2027-01-30"
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 409 | `TEACHER_NOT_BOOKABLE` | `takingNewStudents` is false, and the student does not learn with them | This teacher is not taking new students |
| 400 | `BOOKING_NEEDS_TIMES` | send `groupId`, or `slotIds` with `place` | Choose either a group, or one or two free times with a place |
| 400 | `VALIDATION_FAILED` | `sessions` is missing for `SEVERAL_SESSIONS`, or sent for another length | Some fields are not valid |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher in an open season | Group not found |
| 409 | `GROUP_FULL` | no seat is left | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TIME_TAKEN` | a slot is not free any more, or the two are at the same time | This time is no longer free, please choose another |
| 409 | `BOOKING_EXISTS` | the student has an open booking with this teacher in this season | This student already has a booking or a request with this teacher |
| 400 | `PLACE_NOT_TAUGHT` | the teacher does not teach there | Add this place to your places and prices before creating a group there |
| 409 | `PAYMENT_WAY_OFF` | `payWith` is not one of those in the options | This teacher cannot be paid in this way now. Please choose another |
| 409 | `BOOKING_NO_PRICE` | no price for this grade and place | The teacher has not set a price for this grade at this place |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

<a id="bk-new"></a>

### Ask for a booking

`POST /api/me/bookings`

Needs `MY_BOOKINGS_UPDATE`. The teacher has 24 hours to answer, but never longer than until the first lesson. The price stays that of now. A student has one open booking with each teacher in a season.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `teacherId` | UUID | yes |  |
| `childId` | UUID | no | Null when I am the student |
| `groupId` | UUID | no | One of the groups in the options. The student comes to all of its lessons |
| `slotIds` | list of UUID | no | at least one; at most 2; One or two of the free times in the options, for which the teacher then makes a group |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only with `slotIds` |
| `length` | `ONE_SESSION` \| `SEVERAL_SESSIONS` \| `TERM` \| `FULL_YEAR` | yes |  |
| `sessions` | number | no | Only for `SEVERAL_SESSIONS`, and needed then |
| `note` | text | no | up to 500 characters |
| `payWith` | `CASH` \| `ONLINE` | no | One of `payWith` in the options. Left out means `CASH` |

```http
POST /api/me/bookings
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "teacherId": "01a2c9a2-aaeb-754b-96d0-fbf9ddc9ae8b",
  "childId": "01a2c9a2-aff8-7558-9f19-8cc9987bf3e0",
  "groupId": "01a2c9a2-b215-772f-b99b-a04de7a9a1fa",
  "length": "TERM",
  "note": "She is shy at first.",
  "payWith": "ONLINE"
}
```

#### Response

Status 201: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "booking": {
      "id": "01a2c9a3-c157-7c31-a5ea-5a6f4cb72f14",
      "status": "WAITING",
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
      "createdAt": "2026-12-31T01:08:02.007782Z",
      "answerBy": "2027-01-01T01:08:02.007676Z",
      "closedAt": null,
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": null,
      "lastDate": null,
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "ONLINE",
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
| 404 | `USER_NOT_FOUND` | no such active teacher | User not found |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 409 | `TEACHER_NOT_BOOKABLE` | `takingNewStudents` is false, and the student does not learn with them | This teacher is not taking new students |
| 400 | `BOOKING_NEEDS_TIMES` | send `groupId`, or `slotIds` with `place` | Choose either a group, or one or two free times with a place |
| 400 | `VALIDATION_FAILED` | `sessions` is missing for `SEVERAL_SESSIONS`, or sent for another length | Some fields are not valid |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher in an open season | Group not found |
| 409 | `GROUP_FULL` | no seat is left | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TIME_TAKEN` | a slot is not free any more, or the two are at the same time | This time is no longer free, please choose another |
| 409 | `BOOKING_EXISTS` | the student has an open booking with this teacher in this season | This student already has a booking or a request with this teacher |
| 400 | `PLACE_NOT_TAUGHT` | the teacher does not teach there | Add this place to your places and prices before creating a group there |
| 409 | `PAYMENT_WAY_OFF` | `payWith` is not one of those in the options | This teacher cannot be paid in this way now. Please choose another |
| 409 | `BOOKING_NO_PRICE` | no price for this grade and place | The teacher has not set a price for this grade at this place |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |

For example, status 404:

```json
{
  "success": false,
  "code": "USER_NOT_FOUND",
  "message": "User not found",
  "data": null,
  "errors": {}
}
```

## Fields of the answers

### BookingOptionsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `teacher` | [PersonOption](#personoption) | no |  |
| `takingNewStudents` | true or false | no | When false, only students who already learn with the teacher can book |
| `groups` | list of [BookableGroup](#bookablegroup) | no | Those for the grade of the student, also full ones, in seasons that have not ended |
| `freeSlots` | list of [BookableSlot](#bookableslot) | no | Times without a group |
| `prices` | list of [PriceResponse](#priceresponse) | no | EGP for one session, for the grade of the student. All grades when it is not known |
| `payWith` | list of `CASH` \| `ONLINE` | no | How this teacher can be paid now |

### BookingQuoteResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `sessions` | number | no |  |
| `price` | number | no |  |
| `total` | number | no |  |
| `payments` | list of [PlannedPayment](#plannedpayment) | no |  |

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

### BookableSlot

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `slot` | [SlotResponse](#slotresponse) | no |  |
| `seasonId` | UUID | no |  |
| `endDate` | date `2028-09-16` | no |  |

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |

### PlannedPayment

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `number` | number | no |  |
| `sessions` | number | no |  |
| `amount` | number | no |  |
| `firstDate` | date `2028-09-16` | no |  |
| `lastDate` | date `2028-09-16` | no |  |
| `dueDate` | date `2028-09-16` | no |  |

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

### GroupCenter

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

### AskedFor

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `sessions` | number | no |  |
| `price` | number | no |  |
| `total` | number | no |  |

### PaidOnline

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `cardEnding` | text | yes |  |
| `receiptNumber` | text | yes |  |
