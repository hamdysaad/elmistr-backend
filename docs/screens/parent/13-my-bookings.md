# My bookings

Parent app, design screen 4.5, 4.6, 4.11 to 4.13. [All screens](../README.md) · [Rules for every call](../README.md#rules)

`WAITING`: the teacher has until `answerBy`. `OFFERED`: compare `asked` with the rest, and answer before `answerBy`. `ACCEPTED`: the student is in the group, so bring the first payment in cash (4.13), or pay it online before `payBy` (see Pay online), or the seat is free again. `CONFIRMED`: the first payment has been marked, and the `address` is there. Closed: `DECLINED` with its reason, `NOT_ANSWERED`, `NOT_PAID`, `CANCELLED`, `ENDED` and `FINISHED`. Cancelling cannot be undone, but the parent can ask again.

## Calls

| When | Endpoints |
|---|---|
| Opens, or scrolls | [`GET /api/me/bookings`](#bk-list) |
| Opens one | [`GET /api/me/bookings/{id}`](#bk) |
| Agree to the offered group (4.11) | [`POST /api/me/bookings/{id}/accept-offer`](#bk-accept-offer) |
| No, thank you, or cancel (4.6) | [`POST /api/me/bookings/{id}/cancel`](#bk-cancel) |

## Endpoints

<a id="bk-list"></a>

### List my bookings

`GET /api/me/bookings`

Needs `MY_BOOKINGS_READ`. The latest first. `studentId` is that of a child, or mine. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `studentId` | query | UUID | no |  |
| `status` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/me/bookings?studentId=01a2c982-9d10-7737-bd6c-4d7da05a777a
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [BookingResponse](#bookingresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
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
      {
        "id": "01a2c982-d527-7dce-80fe-44fb8ed29329",
        "status": "DECLINED",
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
        "note": null,
        "createdAt": "2026-12-31T00:32:04.391914Z",
        "answerBy": "2027-01-01T00:32:04.391782Z",
        "closedAt": "2026-12-31T00:32:04.400965Z",
        "declineReason": "FULL",
        "message": "The group is full this month.",
        "suggestedGroup": null,
        "firstDate": null,
        "lastDate": null,
        "paid": 0,
        "notPaid": 0,
        "late": false,
        "payWith": "CASH",
        "payBy": null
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

<a id="bk-accept-offer"></a>

### Accept the group that the teacher offered

`POST /api/me/bookings/{id}/accept-offer`

Needs `MY_BOOKINGS_UPDATE`. Only while the booking is `OFFERED`. To refuse it, cancel the booking.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/bookings/01a2c982-d50e-78bc-ab12-8aa5c85ca6c3/accept-offer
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
      "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
      "status": "ACCEPTED",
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
      "firstDate": "2027-01-06",
      "lastDate": "2027-01-06",
      "paid": 0,
      "notPaid": 230,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b4c6-7ecc-ab77-685e87145571",
        "bookingId": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
          "fullName": "حمزة خالد"
        },
        "group": {
          "id": "01a2c982-9f55-7b3f-943c-1860b08895e2",
          "name": "Private"
        },
        "number": 1,
        "sessions": 1,
        "missed": 0,
        "price": 230,
        "amount": 230,
        "firstDate": "2027-01-06",
        "lastDate": "2027-01-06",
        "dueDate": "2027-01-06",
        "seatKeptUntil": "2027-01-13",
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
| 404 | `BOOKING_NOT_FOUND` | no such booking of this user | Booking not found |
| 409 | `BOOKING_NOT_WAITING` | not `OFFERED`, or `answerBy` has passed | This request has already been answered or closed |
| 409 | `GROUP_FULL` | the seats are taken | There are not enough seats in this group |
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

<a id="bk-cancel"></a>

### Cancel a booking

`POST /api/me/bookings/{id}/cancel`

Needs `MY_BOOKINGS_UPDATE`. Only before the first payment. If the student was already in the group, they leave it. Lessons they came to are still to be paid.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
POST /api/me/bookings/01a2c982-d50e-78bc-ab12-8aa5c85ca6c3/cancel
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
      "id": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
      "status": "CANCELLED",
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
      "closedAt": "2026-12-31T00:34:07.195050Z",
      "declineReason": null,
      "message": null,
      "suggestedGroup": null,
      "firstDate": "2027-01-06",
      "lastDate": "2027-01-06",
      "paid": 0,
      "notPaid": 0,
      "late": false,
      "payWith": "CASH",
      "payBy": null
    },
    "payments": [
      {
        "id": "01a2c984-b4c6-7ecc-ab77-685e87145571",
        "bookingId": "01a2c982-d50e-78bc-ab12-8aa5c85ca6c3",
        "teacher": {
          "id": "01a2c982-9825-7b16-9af1-61ed26afb690",
          "fullName": "Hala Mostafa"
        },
        "parent": {
          "id": "01a2c982-9c8f-714b-9d54-334b3b37a576",
          "fullName": "خالد عبد الله"
        },
        "student": {
          "id": "01a2c982-9c96-78d0-ab9d-f1329c79cbe9",
          "fullName": "حمزة خالد"
        },
        "group": {
          "id": "01a2c982-9f55-7b3f-943c-1860b08895e2",
          "name": "Private"
        },
        "number": 1,
        "sessions": 1,
        "missed": 0,
        "price": 230,
        "amount": 230,
        "firstDate": "2027-01-06",
        "lastDate": "2027-01-06",
        "dueDate": "2027-01-06",
        "seatKeptUntil": "2027-01-13",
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
| 404 | `BOOKING_NOT_FOUND` | no such booking of this user | Booking not found |
| 409 | `BOOKING_PAID` | ask the teacher to end it | This booking has been paid. Ask the teacher to end it |
| 409 | `BOOKING_CLOSED` | it is closed already | This booking is closed |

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

### Page

| Field | Type | Notes |
|---|---|---|
| `items` | list | in order |
| `page` | number | starts at 0 |
| `size` | number | up to 100 |
| `totalItems` | number | |
| `totalPages` | number | there is more while `page + 1 < totalPages` |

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

### PaidOnline

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `way` | `CARD` \| `WALLET` \| `STORE` | no |  |
| `cardEnding` | text | yes |  |
| `receiptNumber` | text | yes |  |
