# Places and prices

Teacher app, design screen 5.1 to 5.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The request replaces everything: a place or price left out is deleted, and so is a location. Parents find the teacher at a home only when it has `lat` and `lng`: for "Up to 5 km from you" that is where the teacher sets out from. They see it only roughly. The app sends all four prices of a grade and place, or none.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/grades/options`](#grades) |
| Finds a center: `size` 50 | [`GET /api/centers/options`](#centers) |
| Save changes | [`PUT /api/me/teacher/places-and-prices`](#places-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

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
            "id": "01a2cb6d-d88d-7ddf-948e-c057aef9fb95",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-d8fd-7851-bb56-9164c7c156b5",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22205,
                "uploadedAt": "2026-12-31T09:28:23.549169Z"
              },
              {
                "id": "01a2cb6d-d91a-72ac-8143-56832f8f14eb",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:23.578006Z"
              }
            ]
          },
          {
            "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-df76-70b4-825a-fe87532e56a1",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:25.205970Z"
              },
              {
                "id": "01a2cb6d-df8e-7a7a-804b-e538c2397c3e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21557,
                "uploadedAt": "2026-12-31T09:28:25.230488Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null,
        "lat": null,
        "lng": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10,
        "lat": 30.0444,
        "lng": 31.2156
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
        "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
        "name": "Nile Learning Center",
        "address": "12 Tahrir Street, Dokki, Giza",
        "lat": 30.0385,
        "lng": 31.2118,
        "active": true,
        "media": [
          {
            "id": "01a2c88e-1b98-7ef1-8579-a26ffe15c122",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 20738,
            "uploadedAt": "2026-12-30T20:04:46.104631Z"
          },
          {
            "id": "01a2c88e-1be0-7283-8f62-3a0debb36408",
            "kind": "IMAGE",
            "contentType": "image/jpeg",
            "sizeBytes": 22217,
            "uploadedAt": "2026-12-30T20:04:46.176056Z"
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

Needs `MY_TEACHING_UPDATE`. Send the whole screen: a place or price left out is removed, and so are the prices of a removed place. Prices are whole EGP for one session, one row for each grade and place, only for grades in the teacher profile. Parents find the teacher at a home only when it has `lat` and `lng`. Works while the account is under review.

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
| `lat` | number | no | -90 to 90; only for `TEACHER_HOME`, and for `STUDENT_HOME`, where the teacher sets out from; send both or neither |
| `lng` | number | no | -180 to 180; as `lat` |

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
        "01a2cb6d-d88d-7ddf-948e-c057aef9fb95",
        "01a2cb6d-df5f-7322-8c2e-dc636627e78d"
      ]
    },
    {
      "place": "STUDENT_HOME",
      "maxDistanceKm": 10,
      "lat": 30.0444,
      "lng": 31.2156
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
            "id": "01a2cb6d-d88d-7ddf-948e-c057aef9fb95",
            "name": "Nile Learning Center",
            "address": "12 Tahrir Street, Dokki, Giza",
            "lat": 30.0385,
            "lng": 31.2118,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-d8fd-7851-bb56-9164c7c156b5",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 22205,
                "uploadedAt": "2026-12-31T09:28:23.549169Z"
              },
              {
                "id": "01a2cb6d-d91a-72ac-8143-56832f8f14eb",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:23.578006Z"
              }
            ]
          },
          {
            "id": "01a2cb6d-df5f-7322-8c2e-dc636627e78d",
            "name": "سنتر النور",
            "address": "45 شارع عباس العقاد، مدينة نصر، القاهرة",
            "lat": 30.0626,
            "lng": 31.3379,
            "active": true,
            "media": [
              {
                "id": "01a2cb6d-df76-70b4-825a-fe87532e56a1",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 20777,
                "uploadedAt": "2026-12-31T09:28:25.205970Z"
              },
              {
                "id": "01a2cb6d-df8e-7a7a-804b-e538c2397c3e",
                "kind": "IMAGE",
                "contentType": "image/jpeg",
                "sizeBytes": 21557,
                "uploadedAt": "2026-12-31T09:28:25.230488Z"
              }
            ]
          }
        ],
        "address": null,
        "maxDistanceKm": null,
        "lat": null,
        "lng": null
      },
      {
        "place": "STUDENT_HOME",
        "centers": [],
        "address": null,
        "maxDistanceKm": 10,
        "lat": 30.0444,
        "lng": 31.2156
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

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `PLACE_NOT_DESCRIBED` | `OTHER` without `address` | Describe the other place where you teach |
| 400 | `INVALID_LOCATION` | only one of `lat` and `lng` | Send both the latitude and the longitude |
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

<a id="seasons"></a>

### List my seasons

`GET /api/me/teacher/seasons`

Needs `MY_SEASONS_READ`. The latest first, also those of centers where I teach a group.

#### Request

```http
GET /api/me/teacher/seasons
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [SeasonResponse](#seasonresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "center": null,
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    {
      "id": "01a2c88e-2267-7b12-b842-056f36b97cc5",
      "center": null,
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

<a id="season"></a>

### Get a season with its groups

`GET /api/me/teacher/seasons/{id}`

Needs `MY_SEASONS_READ`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [SeasonDetailsResponse](#seasondetailsresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "season": {
      "id": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
      "center": null,
      "startDate": "2026-09-30",
      "endDate": "2027-05-30",
      "status": "OPEN",
      "groupCount": 6,
      "studentCount": 6
    },
    "groups": [
      {
        "id": "01a2c88e-2236-737c-9f0f-c314f020e640",
        "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "teacher": {
          "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
          "fullName": "Hala Mostafa"
        },
        "name": "Prep 3 A",
        "grade": "PREP_3",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
          "name": "Nile Learning Center"
        },
        "seats": 12,
        "studentCount": 3,
        "slots": [
          {
            "id": "01a2c88e-2231-773b-a523-a4c97258ef72",
            "day": "SATURDAY",
            "date": null,
            "startTime": "17:00",
            "minutes": 90
          },
          {
            "id": "01a2c88e-2231-7b2b-8518-cc12d54b126f",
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
        "id": "01a2c88e-225b-7445-80af-0212bf968af7",
        "seasonId": "01a2c88e-2228-7574-aa4c-277a6dc015bd",
        "teacher": {
          "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
          "fullName": "Hala Mostafa"
        },
        "name": "Prep 2 B",
        "grade": "PREP_2",
        "place": "CENTER",
        "center": {
          "id": "01a2c88e-20c2-77a1-931a-2d7d13e014d5",
          "name": "سنتر النور"
        },
        "seats": 10,
        "studentCount": 1,
        "slots": [
          {
            "id": "01a2c88e-2259-744d-b3af-19354caa6350",
            "day": "SUNDAY",
            "date": null,
            "startTime": "16:00",
            "minutes": 90
          },
          {
            "id": "01a2c88e-2259-7526-b439-71a96046f579",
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
    ],
    "progress": {
      "sessionCount": 34,
      "attendancePercent": 86
    },
    "groupProgress": [
      {
        "groupId": "01a2c88e-2236-737c-9f0f-c314f020e640",
        "progress": {
          "sessionCount": 4,
          "attendancePercent": 83
        }
      },
      {
        "groupId": "01a2c88e-225b-7445-80af-0212bf968af7",
        "progress": {
          "sessionCount": 2,
          "attendancePercent": 100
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
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 409 | `PLAN_NEEDED` | it has ended, and the teacher is on the Free plan | Old seasons are not part of the Free plan. Choose a bigger plan to open them |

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

### SeasonResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `center` | [GroupCenter](#groupcenter) | yes | the center it belongs to; null for one of a teacher |
| `startDate` | date `2028-09-16` | no |  |
| `endDate` | date `2028-09-16` | no |  |
| `status` | `OPEN` \| `SAVED` | no | `SAVED` after its last day: read only |
| `groupCount` | number | no |  |
| `studentCount` | number | no |  |

### SeasonDetailsResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `season` | [SeasonResponse](#seasonresponse) | no |  |
| `groups` | list of [GroupResponse](#groupresponse) | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |
| `groupProgress` | list of [GroupProgressResponse](#groupprogressresponse) | no | in the same order as `groups` |

### PlaceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `centers` | list of [CenterOption](#centeroption) | no |  |
| `address` | text | yes |  |
| `maxDistanceKm` | number | yes |  |
| `lat` | number | yes |  |
| `lng` | number | yes |  |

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

### GroupCenter

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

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

### ProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `sessionCount` | number | no | those that have ended |
| `attendancePercent` | number | yes | came, also late; null while nobody was expected |

### GroupProgressResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `groupId` | UUID | no |  |
| `progress` | [ProgressResponse](#progressresponse) | no |  |

### GroupTeacher

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `fullName` | text | no |  |

### SlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
