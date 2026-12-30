# Places and prices

Teacher app, design screen 5.1 to 5.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The request replaces everything: a place or price left out is deleted. The app sends all four prices of a grade and place, or none.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/grades/options`](#grades) |
| Finds a center: `size` 50 | [`GET /api/centers/options`](#centers) |
| Save changes | [`PUT /api/me/teacher/places-and-prices`](#places-save)<br>[`GET /api/me/teacher/sessions`](#sessions)<br>[`GET /api/me/teacher/sessions/{id}`](#session) |

## Endpoints

<a id="profile"></a>

### Get my teacher profile

`GET /api/me/teacher/profile`

Needs `MY_TEACHING_READ`.

#### Request

```http
GET /api/me/teacher/profile
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [TeacherProfileResponse](#teacherprofileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "about": "I explain maths and physics step by step, with a short test every week.",
    "yearsOfExperience": 12,
    "takingNewStudents": true,
    "grades": [
      "PREP_1",
      "PREP_2"
    ],
    "subjects": [
      "MATH",
      "PHYSICS"
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="places"></a>

### Get where I teach and my prices

`GET /api/me/teacher/places-and-prices`

Needs `MY_TEACHING_READ`.

#### Request

```http
GET /api/me/teacher/places-and-prices
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [PlacesAndPricesResponse](#placesandpricesresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "places": [
      {
        "place": "CENTER",
        "centers": [
          {
            "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a375-72c4-9faa-33435ff903b8",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22260,
                "uploadedAt": "2026-12-30T00:15:52.180880Z"
              },
              {
                "id": "01a2c44d-a3ac-7845-afd6-3de7f81ea70e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20579,
                "uploadedAt": "2026-12-30T00:15:52.236437Z"
              }
            ]
          },
          {
            "id": "01a2c44d-a88c-724d-bbba-2454a76bfde9",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a89f-7ff7-a18a-973806e40f7d",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21688,
                "uploadedAt": "2026-12-30T00:15:53.503933Z"
              },
              {
                "id": "01a2c44d-a8b5-7e72-97b1-6f3237eff80f",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22555,
                "uploadedAt": "2026-12-30T00:15:53.525830Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10
      }
    ],
    "prices": [
      {
        "grade": "PREP_1",
        "place": "CENTER",
        "oneSession": 180,
        "severalSessions": 170,
        "term": 160,
        "fullYear": 150
      },
      {
        "grade": "PREP_1",
        "place": "STUDENT_HOME",
        "oneSession": 230,
        "severalSessions": 220,
        "term": 210,
        "fullYear": 200
      }
    ]
  },
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="grades"></a>

### List the grades to choose from

`GET /api/grades/options`

Any signed-in account. For anyone signed in: all of them, in order and in the language of the caller. Send `code` wherever a request needs a grade. Offer only those with `active` true.

#### Request

```http
GET /api/grades/options
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [CatalogOption](#catalogoption).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "code": "PRIMARY_4",
      "name": "Primary 4",
      "active": true
    },
    {
      "code": "PRIMARY_5",
      "name": "Primary 5",
      "active": true
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="centers"></a>

### Search the centers a teacher can choose

`GET /api/centers/options`

Any signed-in account. `search` matches part of the name or address.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |

```http
GET /api/centers/options?search=nile&size=50
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [CenterOption](#centeroption).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "name": "Nile Learning Center",
        "address": "12 Tahrir Street, Dokki, Giza",
        "lat": 30.0385,
        "lng": 31.2118,
        "active": true,
        "media": [
          {
            "id": "01a2c44d-a375-72c4-9faa-33435ff903b8",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 22260,
            "uploadedAt": "2026-12-30T00:15:52.180880Z"
          },
          {
            "id": "01a2c44d-a3ac-7845-afd6-3de7f81ea70e",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 20579,
            "uploadedAt": "2026-12-30T00:15:52.236437Z"
          }
        ]
      }
    ],
    "page": 0,
    "size": 50,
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

<a id="places-save"></a>

### Save where I teach and my prices

`PUT /api/me/teacher/places-and-prices`

Needs `MY_TEACHING_UPDATE`. Send the whole screen: a place or price left out is removed, and so are the prices of a removed place. Prices are whole EGP for one session, one row for each grade and place, only for grades in the teacher profile. Works while the account is under review.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `places` | list of `PlaceRequest` | yes | at least one |
| `prices` | list of `PriceRequest` | yes |  |

`PlaceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes |  |
| `centerIds` | list of UUID | no | only for `CENTER` |
| `address` | text | no | up to 300 characters; only for `TEACHER_HOME` and `OTHER`; required for `OTHER` |
| `maxDistanceKm` | number | no | 1 to 100; only for `STUDENT_HOME` |

`PriceRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `grade` | text | yes |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes |  |
| `oneSession` | number | yes | 1 to 100000, whole EGP |
| `severalSessions` | number | yes | 1 to 100000, whole EGP |
| `term` | number | yes | 1 to 100000, whole EGP |
| `fullYear` | number | yes | 1 to 100000, whole EGP |

```http
PUT /api/me/teacher/places-and-prices
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "places": [
    {
      "place": "CENTER",
      "centerIds": [
        "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
        "01a2c44d-a88c-724d-bbba-2454a76bfde9"
      ]
    },
    {
      "place": "STUDENT_HOME",
      "maxDistanceKm": 10
    }
  ],
  "prices": [
    {
      "grade": "PREP_1",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
    },
    {
      "grade": "PREP_2",
      "place": "CENTER",
      "oneSession": 220,
      "severalSessions": 210,
      "term": 200,
      "fullYear": 190
    }
  ]
}
```

#### Response

Status 200: `data` is [PlacesAndPricesResponse](#placesandpricesresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "places": [
      {
        "place": "CENTER",
        "centers": [
          {
            "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a375-72c4-9faa-33435ff903b8",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22260,
                "uploadedAt": "2026-12-30T00:15:52.180880Z"
              },
              {
                "id": "01a2c44d-a3ac-7845-afd6-3de7f81ea70e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20579,
                "uploadedAt": "2026-12-30T00:15:52.236437Z"
              }
            ]
          },
          {
            "id": "01a2c44d-a88c-724d-bbba-2454a76bfde9",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2c44d-a89f-7ff7-a18a-973806e40f7d",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21688,
                "uploadedAt": "2026-12-30T00:15:53.503933Z"
              },
              {
                "id": "01a2c44d-a8b5-7e72-97b1-6f3237eff80f",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22555,
                "uploadedAt": "2026-12-30T00:15:53.525830Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10
      }
    ],
    "prices": [
      {
        "grade": "PREP_1",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
      },
      {
        "grade": "PREP_2",
        "place": "CENTER",
        "oneSession": 220,
        "severalSessions": 210,
        "term": 200,
        "fullYear": 190
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `PLACE_NOT_DESCRIBED` | `OTHER` without `address` | Describe the other place where you teach |
| 400 | `PRICE_WITHOUT_PLACE` | a price for a place that is not sent | Add the place before setting prices for it |
| 400 | `PRICE_WITHOUT_GRADE` | a price for a grade not in the profile | Add the grade to your profile before setting prices for it |
| 400 | `DUPLICATE_PLACE` | a place sent twice | Each kind of place can be added once |
| 400 | `DUPLICATE_PRICE` | a grade and place sent twice | Each grade can have one set of prices at each place |
| 400 | `INVALID_CENTER` | unknown or not active | Choose centers from the list |

For example, status 400:

```json
{
  "success": false,
  "code": "PLACE_NOT_DESCRIBED",
  "message": "Describe the other place where you teach",
  "data": null,
  "errors": {}
}
```

<a id="sessions"></a>

### List my sessions

`GET /api/me/teacher/sessions`

Needs `MY_SESSIONS_READ`. The latest first.

#### Request

```http
GET /api/me/teacher/sessions
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [SessionResponse](#sessionresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    {
      "id": "01a2c44d-aa0e-705e-b94c-1eeefa5520e6",
      "startDate": "2025-09-30",
      "endDate": "2026-06-30",
      "status": "SAVED",
      "groupCount": 1,
      "studentCount": 1
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="session"></a>

### Get a session with its groups

`GET /api/me/teacher/sessions/{id}`

Needs `MY_SESSIONS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/sessions/01a2c44d-a9ec-7926-ae8d-5c7956200014
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [SessionDetailsResponse](#sessiondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "session": {
      "id": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    "groups": [
      {
        "id": "01a2c44d-a9ef-7d78-a09e-8bce6c4a1feb",
        "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
        "name": "Prep 3 A",
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c44d-a2f8-7062-841a-57b52ed5f0b8",
          "name": "Nile Learning Center"
        },
        "seats": 12,
        "studentCount": 3,
        "slots": [
          {
            "day": "SATURDAY",
            "date": null,
            "startTime": "17:00",
            "minutes": 90
          },
          {
            "day": "TUESDAY",
            "date": null,
            "startTime": "17:00",
            "minutes": 90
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
      {
        "id": "01a2c44d-aa04-73ae-b892-240fdd923039",
        "sessionId": "01a2c44d-a9ec-7926-ae8d-5c7956200014",
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c44d-a88c-724d-bbba-2454a76bfde9",
          "name": "سنتر النور"
        },
        "seats": 10,
        "studentCount": 1,
        "slots": [
          {
            "day": "SUNDAY",
            "date": null,
            "startTime": "16:00",
            "minutes": 90
          },
          {
            "day": "MONDAY",
            "date": "2027-01-04",
            "startTime": "16:00",
            "minutes": 90
          }
        ],
        "price": {
          "grade": "PREP_2",
          "place": "CENTER",
          "oneSession": 200,
          "severalSessions": 190,
          "term": 180,
          "fullYear": 170
        }
      }
    ]
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SESSION_NOT_FOUND` | no such session of this teacher | Session not found |

For example, status 404:

```json
{
  "success": false,
  "code": "SESSION_NOT_FOUND",
  "message": "Session not found",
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

### TeacherProfileResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `about` | text | yes |  |
| `yearsOfExperience` | number | yes |  |
| `takingNewStudents` | true or false | no |  |
| `grades` | list of text | no |  |
| `subjects` | list of text | no |  |

### PlacesAndPricesResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `places` | list of [PlaceResponse](#placeresponse) | no |  |
| `prices` | list of [PriceResponse](#priceresponse) | no |  |

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |

### CenterOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
| `address` | text | yes |  |
| `lat` | number | yes |  |
| `lng` | number | yes |  |
| `active` | true or false | no |  |
| `media` | list of [CenterMediaResponse](#centermediaresponse) | no |  |

### SessionResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `startDate` | date `2028-09-16` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `status` | `OPEN` \| `SAVED` | no | `SAVED` after its last day: read only |
| `groupCount` | number | no |  |
| `studentCount` | number | no |  |

### SessionDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `session` | [SessionResponse](#sessionresponse) | no |  |
| `groups` | list of [GroupResponse](#groupresponse) | no |  |

### PlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `centers` | list of [CenterOption](#centeroption) | no |  |
| `address` | text | yes |  |
| `maxDistanceKm` | number | yes |  |

### PriceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `oneSession` | number | no |  |
| `severalSessions` | number | no |  |
| `term` | number | no |  |
| `fullYear` | number | no |  |

### CenterMediaResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `IMAGE` \| `VIDEO` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |

### GroupResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `sessionId` | UUID | no |  |
| `name` | text | no |  |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | only for `CENTER` |
| `seats` | number | no |  |
| `studentCount` | number | no |  |
| `slots` | list of [SlotResponse](#slotresponse) | no |  |
| `price` | [PriceResponse](#priceresponse) | yes | null when no price is set for this grade and place |

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

### SlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
