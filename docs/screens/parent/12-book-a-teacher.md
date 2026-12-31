# Book a teacher

Parent app, design screen 4.1 to 4.4, 4.9, 4.10. [All screens](../README.md) · [Rules for every call](../README.md#rules)

There is no search for teachers yet. The id of a teacher comes from the teachers that the family already has (`GET /api/me/memberships`, or that of a child). Send `groupId` for a group, or one or two `slotIds` with a `place` for free times. `length` is `ONE_SESSION`, `SEVERAL_SESSIONS` (2 to 15), `TERM` (16 weeks) or `FULL_YEAR` (32 weeks). Everything is paid in cash for now, so there is nothing to choose for that. The dates in the price are as if the teacher accepts today.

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
GET /api/me/bookings/options/01a2c982-9825-7b16-9af1-61ed26afb690?childId=01a2c982-9d10-7737-bd6c-4d7da05a777a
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
      "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
      "fullName": "Hala Mostafa"
    },
    "takingNewStudents": true,
    "groups": [
      {
        "id": "01a2c982-9f38-72f5-8461-b62c89982832",
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c982-9d51-71eb-a11f-8bb62dcc7af3",
          "name": "سنتر النور"
        },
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
        "seatsLeft": 9,
        "endDate": "2027-05-31"
      },
      {
        "id": "01a2c982-a05d-731e-928a-c732d5a38f1e",
        "name": "Prep 2 Exam revision",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c982-974c-7e7a-a32a-aabbf429475a",
          "name": "Nile Learning Center"
        },
        "slots": [
          {
            "id": "01a2c982-a057-7ed0-b163-8577825e0cf4",
            "day": "FRIDAY",
            "date": "2027-01-01",
            "startTime": "18:00",
            "minutes": 90
          },
          {
            "id": "01a2c982-a057-7fe7-8cd2-094f16af97c0",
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
          "id": "01a2c982-a0e8-788f-9129-8d6aa42fc742",
          "day": "SUNDAY",
          "date": null,
          "startTime": "08:00",
          "minutes": 90
        },
        "seasonId": "01a2c982-9ee2-78c4-ae9a-c48354f6d955",
        "endDate": "2027-05-31"
      },
      {
        "slot": {
          "id": "01a2c982-a0e8-799d-b6ba-e0d9727f645d",
          "day": "THURSDAY",
          "date": null,
          "startTime": "08:00",
          "minutes": 90
        },
        "seasonId": "01a2c982-9ee2-78c4-ae9a-c48354f6d955",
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

```http
POST /api/me/bookings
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

Status 201: `data` is [BookingDetailsResponse](#bookingdetailsresponse).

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
      "late": false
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
| `method` | `CASH` | no |  |
| `paidAt` | time in UTC | yes |  |
| `markedBy` | [PersonOption](#personoption) | yes | Who said that the money arrived |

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
