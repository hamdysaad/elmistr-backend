# Find a teacher

Parent app, design screen 3.1 to 3.4, 3.6, 3.7. [All screens](../README.md) · [Rules for every call](../README.md#rules)

`lat` and `lng` are the point to look around: where the phone is, or the area that the parent chose (3.3). The backend does not save it. Round it to 3 decimals, which is about 100 m, because it is in the address of the request. `childId` is "For" (3.3); leave it out for "For me" (3.7). The tabs are `place`: none for All, then `CENTER`, `STUDENT_HOME` for "My home" and `TEACHER_HOME`. The first of `places` is what the card shows, and each with `lat` is a pin. Homes are only shown roughly. When nothing is found (3.2), offer a bigger `distanceKm`. Ratings are not built yet, so there are none to show or filter by.

## Calls

| When | Endpoints |
|---|---|
| Opens, moves the point, changes a filter, or scrolls | [`GET /api/teachers`](#teachers) |
| Shows the photos | [`GET /api/teachers/{id}/photo`](#teacher-photo) |
| Opens a teacher (3.4) | [`GET /api/teachers/{id}`](#teacher) |

## Endpoints

<a id="teachers"></a>

### Find teachers nearby

`GET /api/teachers`

Needs `MY_BOOKINGS_READ`. The nearest first, from the point `lat` and `lng`, which are required. Only teachers who take new students and have a price for the grade of the student. Without `childId` I am the student. `distanceKm` is from 1 to 100, and a teacher who comes to the student must also travel that far. `maxPrice` is for one session. `days` can be repeated, and finds teachers who are free on one of them. Without a `place` those who only teach elsewhere, such as online, are left out: ask for `OTHER`, which ignores the distance. `page` starts at 0 and `size` is at most 100.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `lat` | query | number | no |  |
| `lng` | query | number | no |  |
| `childId` | query | UUID | no |  |
| `subject` | query | text | no |  |
| `place` | query | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `distanceKm` | query | number | no | 3 |
| `maxPrice` | query | number | no |  |
| `days` | query | list of `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/teachers?lat=30.063&lng=31.338&childId=01a2cb6d-de41-7cc0-8794-4a80d14dfabd&distanceKm=10&days=SATURDAY&days=SUNDAY
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [FoundTeacherResponse](#foundteacherresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2cb6d-dfce-7dfb-801d-95d037c1f4ad",
        "fullName": "Nour Samir",
        "photoId": "01a2cb6d-e001-70c4-915d-b25fa55a084b",
        "subjects": [
          "ENGLISH",
          "MATH"
        ],
        "grades": [
          "PREP_3",
          "SEC_1"
        ],
        "yearsOfExperience": 6,
        "freeDays": [
          "SUNDAY",
          "MONDAY"
        ],
        "places": [
          {
            "place": "CENTER",
            "center": {
              "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
              "name": "سنتر النور"
            },
            "distanceKm": 0.0,
            "lat": 30.0626,
            "lng": 31.3379,
            "approximate": false,
            "price": 160
          },
          {
            "place": "STUDENT_HOME",
            "center": null,
            "distanceKm": 0.7,
            "lat": 30.0675,
            "lng": 31.3425,
            "approximate": true,
            "price": 210
          }
        ]
      },
      {
        "id": "01a2cb6d-d959-76e1-83b0-d328bdf0ce11",
        "fullName": "Hala Mostafa",
        "photoId": "01a2cb6d-d9c1-7266-94b2-b66bfeddacc2",
        "subjects": [
          "MATH",
          "PHYSICS"
        ],
        "grades": [
          "PREP_1",
          "PREP_2"
        ],
        "yearsOfExperience": 12,
        "freeDays": [
          "SUNDAY",
          "THURSDAY"
        ],
        "places": [
          {
            "place": "CENTER",
            "center": {
              "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
              "name": "سنتر النور"
            },
            "distanceKm": 0.0,
            "lat": 30.0626,
            "lng": 31.3379,
            "approximate": false,
            "price": 220
          }
        ]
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
| 400 | `INVALID_LOCATION` | not both of `lat` and `lng`, or not on the map | Send both the latitude and the longitude |
| 400 | `INVALID_PARAMETER` | `distanceKm` is not from 1 to 100, or an unknown `place` or day | A request parameter is missing or not valid |
| 400 | `INVALID_PAGE` | `size` is over 100 | The page must be 0 or more, and the page size between 1 and 100 |
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_LOCATION",
  "message": "Send both the latitude and the longitude",
  "data": null,
  "errors": {}
}
```

<a id="teacher-photo"></a>

### Get the photo of a teacher

`GET /api/teachers/{id}/photo`

Needs `MY_BOOKINGS_READ`. The image itself. Only a photo that an admin has checked. Not the base response: the bytes of the image. Keep it under its `photoId`, which changes with the photo. An error is still the base response.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/teachers/01a2cb6d-d959-76e1-83b0-d328bdf0ce11/photo
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: the bytes of the file.

```http
HTTP/1.1 200
Content-Type: image/jpeg

(the bytes)
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `FILE_NOT_FOUND` | no checked photo, or no such active teacher | File not found |

For example, status 404:

```json
{
  "success": false,
  "code": "FILE_NOT_FOUND",
  "message": "File not found",
  "data": null,
  "errors": {}
}
```

<a id="teacher"></a>

### See a teacher

`GET /api/teachers/{id}`

Needs `MY_BOOKINGS_READ`. What a teacher tells parents, with the prices for the grade of the student and the weekly times. Without `childId` I am the student. Send `lat` and `lng` to get the distances. To book, see what the teacher offers.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |
| `childId` | query | UUID | no |  |
| `lat` | query | number | no |  |
| `lng` | query | number | no |  |

```http
GET /api/teachers/01a2cb6d-d959-76e1-83b0-d328bdf0ce11?childId=01a2cb6d-de41-7cc0-8794-4a80d14dfabd&lat=30.063&lng=31.338
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [PublicTeacherResponse](#publicteacherresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2cb6d-d959-76e1-83b0-d328bdf0ce11",
    "fullName": "Hala Mostafa",
    "photoId": "01a2cb6d-d9c1-7266-94b2-b66bfeddacc2",
    "about": "I explain maths and physics step by step, with a short test every week.",
    "yearsOfExperience": 12,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "grades": [
      "PREP_1",
      "PREP_2"
    ],
    "idChecked": true,
    "degreeChecked": true,
    "takingNewStudents": true,
    "places": [
      {
        "place": "CENTER",
        "center": {
          "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
          "name": "سنتر النور"
        },
        "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
        "distanceKm": 0.0,
        "lat": 30.0626,
        "lng": 31.3379,
        "approximate": false,
        "maxDistanceKm": null,
        "groupSeats": null,
        "prices": [
          {
            "grade": "PREP_3",
            "place": "CENTER",
            "oneSession": 220,
            "severalSessions": 210,
            "term": 200,
            "fullYear": 190
          }
        ]
      },
      {
        "place": "STUDENT_HOME",
        "center": null,
        "address": null,
        "distanceKm": 11.8,
        "lat": 30.0425,
        "lng": 31.2175,
        "approximate": true,
        "maxDistanceKm": 10,
        "groupSeats": null,
        "prices": [
          {
            "grade": "PREP_3",
            "place": "STUDENT_HOME",
            "oneSession": 270,
            "severalSessions": 260,
            "term": 250,
            "fullYear": 240
          }
        ]
      }
    ],
    "times": [
      {
        "day": "SATURDAY",
        "date": null,
        "startTime": "10:00",
        "minutes": 90,
        "free": true
      },
      {
        "day": "SATURDAY",
        "date": null,
        "startTime": "13:00",
        "minutes": 90,
        "free": true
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
| 400 | `INVALID_LOCATION` | not both of `lat` and `lng`, or not on the map | Send both the latitude and the longitude |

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

### Page

| Field | Type | Notes |
|---|---|---|
| `items` | list | in order |
| `page` | number | starts at 0 |
| `size` | number | up to 100 |
| `totalItems` | number | |
| `totalPages` | number | there is more while `page + 1 < totalPages` |

### FoundTeacherResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `photoId` | UUID | yes | Null without a checked photo. It changes with the photo. Get it from `GET /api/teachers/{id}/photo` |
| `subjects` | list of text | no |  |
| `grades` | list of text | no |  |
| `yearsOfExperience` | number | yes |  |
| `freeDays` | list of `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | Days with a free time, or with a seat in a group for the grade at one of these places. Saturday first |
| `places` | list of [FoundPlaceResponse](#foundplaceresponse) | no | Only those that match the search, the nearest first. Show the first one in the list |

### PublicTeacherResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |
| `photoId` | UUID | yes | Null without a checked photo. It changes with the photo. Get it from `GET /api/teachers/{id}/photo` |
| `about` | text | yes |  |
| `yearsOfExperience` | number | yes |  |
| `subjects` | list of text | no |  |
| `grades` | list of text | no |  |
| `idChecked` | true or false | no | An admin checked both sides of the ID |
| `degreeChecked` | true or false | no | An admin checked a certificate |
| `takingNewStudents` | true or false | no | When false, only students who already learn with the teacher can book |
| `places` | list of [PublicPlaceResponse](#publicplaceresponse) | no | The nearest first. A teacher with several centers has one for each |
| `times` | list of [PublicTimeResponse](#publictimeresponse) | no | Times in seasons that have not ended, Saturday first |

### FoundPlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | Only for `CENTER` |
| `distanceKm` | number | yes | From the point that was sent, in a straight line. For `STUDENT_HOME`, how far the teacher comes. Null for `OTHER` |
| `lat` | number | yes |  |
| `lng` | number | yes |  |
| `approximate` | true or false | no | True for homes: the point and the distance can be a few hundred metres off, so nobody learns where a teacher lives |
| `price` | number | no | EGP for one session. The lowest one when the grade is not known |

### PublicPlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | Only for `CENTER` |
| `address` | text | yes | Of the center, or what `OTHER` is, such as online. That of a home is never sent |
| `distanceKm` | number | yes | Null when no point was sent, or when the place has none |
| `lat` | number | yes |  |
| `lng` | number | yes |  |
| `approximate` | true or false | no | True for homes: the point and the distance can be a few hundred metres off |
| `maxDistanceKm` | number | yes | Only for `STUDENT_HOME`: how far the teacher travels |
| `groupSeats` | number | yes | Seats of the largest group for the grade here. Null without a group |
| `prices` | list of [PriceResponse](#priceresponse) | no | For the grade of the student. All grades when it is not known. Empty when the teacher has no price for it here |

### PublicTimeResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | Null when it repeats every week |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `free` | true or false | no | False when it is full, or for another grade |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |
