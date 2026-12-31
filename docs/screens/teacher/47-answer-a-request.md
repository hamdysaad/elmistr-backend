# Answer a request

Teacher app, design screen 3.3, 3.4, 3.6 to 3.12. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Not built in the app yet. `group` is null when the parent asked for free times. `parent` and `student` are the same person for an adult (3.12). After `PLAN_FULL` (3.11) the request keeps waiting: show Choose a plan. Accepting and declining have no undo, so ask first.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/bookings/{id}`](#t-booking) |
| Accept (3.4) | [`POST /api/me/teacher/bookings/{id}/accept`](#t-accept) |
| The parent asked for free times (3.8): first make a group with exactly the `slots` and the `place` of the request, then accept with its id | [`POST /api/me/teacher/seasons/{id}/groups`](#group-new)<br>[`POST /api/me/teacher/bookings/{id}/accept`](#t-accept) |
| Offer another group (3.9, 3.10) | [`POST /api/me/teacher/bookings/{id}/offer`](#t-offer) |
| Decline (3.6, 3.7) | [`POST /api/me/teacher/bookings/{id}/decline`](#t-decline) |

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

<a id="t-accept"></a>

### Accept a request

`POST /api/me/teacher/bookings/{id}/accept`

Needs `MY_EARNINGS_UPDATE`. The student joins the group at once and the seat is theirs. The first payment is due at the first lesson. If the parent asked for free times, first make a group with exactly these and send its `groupId`. When my plan is full the request keeps waiting. Send `{}` when the parent asked for a group.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `groupId` | UUID | no | Needed when the parent asked for free times: the group that has exactly these |

```http
POST /api/me/teacher/bookings/01a2c984-b3b7-73be-b64a-4b79c8ae2860/accept
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{}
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
| 404 | `BOOKING_NOT_FOUND` | no such booking of this teacher | Booking not found |
| 409 | `BOOKING_NOT_WAITING` | answered, cancelled or closed by itself already | This request has already been answered or closed |
| 400 | `VALIDATION_FAILED` | the parent asked for free times and `groupId` is missing | Some fields are not valid |
| 409 | `BOOKING_OTHER_GROUP` | the group has other times or another place than the parent asked for | This group has other times than the parent asked for. Offer it to the parent instead |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `GROUP_FULL` | the seats are taken, or held for others | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |
| 409 | `PLAN_FULL` | more students than the plan allows; the text names the next plan and its price | The Free plan is full: it is for up to 20 students. The next plan is Start, for 149 EGP a month or 1,190 EGP a season |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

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

<a id="group-new"></a>

### Add a group to a season

`POST /api/me/teacher/seasons/{id}/groups`

Needs `MY_SEASONS_UPDATE`. Its grade and place must be in the teacher's profile. It takes one or more free slots of the season, which must be added first. `SLOT_TAKEN` names the group that already meets then.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `name` | text | yes | up to 100 characters |
| `grade` | text | yes |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes |  |
| `centerId` | UUID | no | only for `CENTER`; may be left out when the teacher has one center |
| `seats` | number | yes | 1 to 500 |
| `slotIds` | list of UUID | yes | at least one; at most 50; at least one; each is a slot of this season that no other group has |

```http
POST /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/groups
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "name": "Prep 3 B",
  "grade": "PREP_3",
  "place": "CENTER",
  "centerId": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
  "seats": 12,
  "slotIds": [
    "01a2c88e-26e9-79a1-b90f-ed9e04607ee2"
  ]
}
```

#### Response

Status 201: `data` is [GroupResponse](#groupresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-2704-71ef-8079-64c81adac480",
    "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
    "teacher": {
      "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
      "fullName": "Hala Mostafa"
    },
    "name": "Prep 3 B",
    "grade": "PREP_3",
    "place": "CENTER",
    "center": {
      "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
      "name": "Nile Learning Center"
    },
    "seats": 12,
    "studentCount": 0,
    "slots": [
      {
        "id": "01a2c88e-26e9-79a1-b90f-ed9e04607ee2",
        "day": "SUNDAY",
        "date": null,
        "startTime": "06:00",
        "minutes": 60
      }
    ],
    "price": {
      "grade": "PREP_3",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 400 | `GRADE_NOT_TAUGHT` | not in the teacher profile | Add this grade to your profile before creating a group for it |
| 400 | `PLACE_NOT_TAUGHT` | not in places and prices | Add this place to your places and prices before creating a group there |
| 400 | `INVALID_CENTER` | not one of their centers, or none sent and they have several | Choose centers from the list |
| 404 | `SLOT_NOT_FOUND` | one of `slotIds` is not a slot of this season | Slot not found in this season |
| 409 | `SLOT_TAKEN` | another group has one of the slots, or meets at that time in another season | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |

For example, status 404:

```json
{
  "success": false,
  "code": "SEASON_NOT_FOUND",
  "message": "Season not found",
  "data": null,
  "errors": {}
}
```

<a id="t-offer"></a>

### Offer another group

`POST /api/me/teacher/bookings/{id}/offer`

Needs `MY_EARNINGS_UPDATE`. The parent has 24 hours to agree, and the seat is held until then. The price is that of the offered group. `asked` in the answer has what the parent asked for first.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `groupId` | UUID | yes |  |

```http
POST /api/me/teacher/bookings/01a2c982-d50e-78bc-ab12-8aa5c85ca6c3/offer
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "groupId": "01a2c982-9f55-7b3f-943c-1860b08895e2"
}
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
      "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
      "status": "OFFERED",
      "teacher": {
        "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
        "fullName": "Hala Mostafa"
      },
      "parent": {
        "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
        "fullName": "خالد عبد الله"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
        "fullName": "حمزة خالد",
        "grade": "PREP_1"
      },
      "group": {
        "id": "01a2c982-9f55-7b3f-943c-1860b08895e2",
        "name": "Private"
      },
      "place": "STUDENT_HOME",
      "slots": [
        {
          "id": "01a2c982-9f52-7408-8656-90d3bd890698",
          "day": "WEDNESDAY",
          "date": null,
          "startTime": "19:00",
          "minutes": 60
        }
      ],
      "length": "ONE_SESSION",
      "sessions": 1,
      "price": 230,
      "total": 230,
      "asked": {
        "place": "CENTER",
        "slots": [
          {
            "id": "01a2c982-a04b-7b85-8a85-430cbbbc75e0",
            "day": "SATURDAY",
            "date": null,
            "startTime": "20:00",
            "minutes": 60
          },
          {
            "id": "01a2c982-a04b-7ca3-b022-76d27e9390ec",
            "day": "MONDAY",
            "date": null,
            "startTime": "20:00",
            "minutes": 60
          }
        ],
        "sessions": 1,
        "price": 180,
        "total": 180
      },
      "address": null,
      "note": null,
      "createdAt": "2026-12-31T00:32:04.366563Z",
      "answerBy": "2027-01-01T00:34:07.156600Z",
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
| 409 | `BOOKING_NOT_WAITING` | answered, cancelled or closed by itself already | This request has already been answered or closed |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `GROUP_FULL` | the seats are taken, or held for others | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | the group is for another grade | A group can only have students of its own grade |
| 409 | `BOOKING_TOO_LONG` | not enough lessons left in the season | There are not enough lessons left in the season for this booking |
| 409 | `BOOKING_NO_PRICE` | the teacher has no price for this grade and place | The teacher has not set a price for this grade at this place |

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

<a id="t-decline"></a>

### Decline a request

`POST /api/me/teacher/bookings/{id}/decline`

Needs `MY_EARNINGS_UPDATE`. The parent sees the reason, the message and the group to ask for instead. It cannot be undone: the parent can ask again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `reason` | `FULL` \| `TOO_FAR` \| `OTHER_GRADE` \| `NO_NEW_STUDENTS` \| `OTHER` | yes |  |
| `message` | text | no | up to 500 characters |
| `suggestedGroupId` | UUID | no | A group that the parent can ask for instead |

```http
POST /api/me/teacher/bookings/01a2c982-d4f1-77ef-952f-1e134121f764/decline
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "reason": "FULL",
  "message": "Try again next term, please."
}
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
      "id": "01a2c982-d4f1-77ef-952f-1e134121f764",
      "status": "DECLINED",
      "teacher": {
        "id": "01a2c982-9db5-7b37-a290-7c8d31a47e23",
        "fullName": "Nour Samir"
      },
      "parent": {
        "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
        "fullName": "خالد عبد الله"
      },
      "student": {
        "kind": "CHILD",
        "id": "01a2c982-9c94-798d-a2e8-51e12d814181",
        "fullName": "سلمى خالد",
        "grade": "SEC_1"
      },
      "group": {
        "id": "01a2c982-a09b-7599-967b-8b0b98952d49",
        "name": "Secondary 1 Maths"
      },
      "place": "CENTER",
      "slots": [
        {
          "id": "01a2c982-a097-793b-88b6-7719b7eb0563",
          "day": "SATURDAY",
          "date": null,
          "startTime": "09:00",
          "minutes": 90
        },
        {
          "id": "01a2c982-a097-7a49-a999-4f0d272d719a",
          "day": "SATURDAY",
          "date": null,
          "startTime": "11:00",
          "minutes": 90
        }
      ],
      "length": "TERM",
      "sessions": 96,
      "price": 160,
      "total": 15360,
      "asked": null,
      "address": null,
      "note": "She needs help with algebra.",
      "createdAt": "2026-12-31T00:32:04.337524Z",
      "answerBy": "2027-02-28T22:00:00Z",
      "closedAt": "2026-12-31T00:34:07.221468Z",
      "declineReason": "FULL",
      "message": "Try again next term, please.",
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
| 409 | `BOOKING_NOT_WAITING` | answered, cancelled or closed by itself already | This request has already been answered or closed |
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |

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

### GroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `seasonId` | UUID | no |  |
| `teacher` | [GroupTeacher](#groupteacher) | no |  |
| `name` | text | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | only for `CENTER` |
| `seats` | number | no |  |
| `studentCount` | number | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `price` | [PriceResponse](#priceresponse) | yes | null when no price is set for this grade and place |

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

### GroupTeacher

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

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

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |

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
