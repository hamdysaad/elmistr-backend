# Grades you teach

Teacher app, design screen 4.2. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Removing a grade deletes its prices, so they are read again.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/grades/options`](#grades) |
| Save | [`PATCH /api/me/teacher/profile`](#profile-save)<br>[`GET /api/me/teacher/places-and-prices`](#places) |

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

<a id="profile-save"></a>

### Update my teacher profile

`PATCH /api/me/teacher/profile`

Needs `MY_TEACHING_UPDATE`. Fields left out are not changed, and an empty `about` removes it. `grades` replaces the whole list, and the prices of a removed grade are deleted. Subjects are changed with `PUT /api/me/subjects`.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `about` | text | no | up to 1000 characters; an empty text removes it |
| `yearsOfExperience` | number | no | 0 to 70 |
| `takingNewStudents` | true or false | no |  |
| `grades` | list of text | no | at least one; replaces the whole list |

```http
PATCH /api/me/teacher/profile
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "about": "Short homework after every lesson.",
  "yearsOfExperience": 12,
  "takingNewStudents": true,
  "grades": [
    "PREP_1",
    "PREP_2"
  ]
}
```

#### Response

Status 200: `data` is [TeacherProfileResponse](#teacherprofileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "about": "Short homework after every lesson.",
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

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_GRADE` | unknown or not active | Choose a grade from the list |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_GRADE",
  "message": "Choose a grade from the list",
  "data": null,
  "errors": {}
}
```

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

## Fields of the answers

### TeacherProfileResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `about` | text | yes |  |
| `yearsOfExperience` | number | yes |  |
| `takingNewStudents` | true or false | no |  |
| `grades` | list of text | no |  |
| `subjects` | list of text | no |  |

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |

### PlacesAndPricesResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `places` | list of [PlaceResponse](#placeresponse) | no |  |
| `prices` | list of [PriceResponse](#priceresponse) | no |  |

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

### CenterMediaResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `IMAGE` \| `VIDEO` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |
