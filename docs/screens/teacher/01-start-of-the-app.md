# Start of the app

Teacher app. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The file is read for the photo only, and a season with its groups once for each one that is `OPEN`. Other screens show these answers without asking again.

## Calls

| When | Endpoints |
|---|---|
| The phone was signed in before | [`GET /api/me`](#me) |
| After signing in, on every start: the shared data | [`GET /api/grades/options`](#grades)<br>[`GET /api/subjects/options`](#subjects)<br>[`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

## Endpoints

<a id="me"></a>

### Get my account

`GET /api/me`

Any signed-in account.

#### Request

```http
GET /api/me
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
    "firstName": "Hala",
    "lastName": "Mostafa",
    "fullName": "Hala Mostafa",
    "email": "teacher1@example.com",
    "emailVerified": false,
    "phone": "+447700900100",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "ACTIVE",
    "roles": [
      "TEACHER"
    ],
    "permissions": [
      "MY_TEACHING_READ",
      "MY_TEACHING_UPDATE"
    ],
    "relation": null,
    "grade": null,
    "subjects": [
      "MATH",
      "PHYSICS"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
    "createdAt": "2026-12-30T20:04:46.234563Z"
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

<a id="subjects"></a>

### List the subjects to choose from

`GET /api/subjects/options`

Public, no token. Needs no token, because teachers choose subjects while signing up. All of them, in order and in the language of the caller. Send `code` wherever a request needs a subject. Offer only those with `active` true.

#### Request

```http
GET /api/subjects/options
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
      "code": "MATH",
      "name": "Mathematics",
      "active": true
    },
    {
      "code": "ARABIC",
      "name": "Arabic",
      "active": true
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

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

<a id="files"></a>

### List my photo, ID and certificates

`GET /api/me/teacher/files`

Needs `MY_DOCUMENTS_READ`.

#### Request

```http
GET /api/me/teacher/files
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [TeacherFileResponse](#teacherfileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-2519-7662-98e2-739f95ba39ea",
      "kind": "PHOTO",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T20:04:48.537354Z",
      "checkedAt": null
    },
    {
      "id": "01a2c88e-2520-7824-a9af-c8fdd59c5049",
      "kind": "ID_FRONT",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T20:04:48.544477Z",
      "checkedAt": null
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="file"></a>

### Download one of my files

`GET /api/me/teacher/files/{id}`

Needs `MY_DOCUMENTS_READ`. The only answer that is not the base response: the bytes of the file, with its `Content-Type`. An error is still the base response.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/files/01a2c88e-2519-7662-98e2-739f95ba39ea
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
| 404 | `FILE_NOT_FOUND` | no such file of this teacher | File not found |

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

### UserResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `firstName` | text | no |  |
| `lastName` | text | no |  |
| `fullName` | text | no |  |
| `email` | text | yes |  |
| `emailVerified` | true or false | no |  |
| `phone` | text | yes |  |
| `phoneVerified` | true or false | no |  |
| `hasPassword` | true or false | no |  |
| `invited` | true or false | no | True while the account exists only because a teacher added a student with this phone number. It has no name until its owner signs up |
| `status` | `ACTIVE` \| `PENDING_APPROVAL` \| `SUSPENDED` | no | a new teacher is `PENDING_APPROVAL` |
| `roles` | list of `SUPER_ADMIN` \| `ADMIN` \| `CENTER` \| `TEACHER` \| `USER` | no |  |
| `permissions` | list of text | no |  |
| `relation` | `MOTHER` \| `FATHER` \| `GUARDIAN` | yes | Only for users with children |
| `grade` | text | yes | The code of the grade a user studies in. Null if they do not study |
| `subjects` | list of text | no | Only for teachers |
| `teachingPlaces` | list of `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no | Only for teachers |
| `managedCenterId` | UUID | yes | Only for center accounts: the center they sign in for |
| `reviewRequestedAt` | time in UTC | yes | null: not sent for review, or the documents changed since |
| `rejectionReason` | text | yes | why an admin sent it back |
| `passwordChangedAt` | time in UTC | yes |  |
| `createdAt` | time in UTC | yes |  |

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |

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

### TeacherFileResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `PHOTO` \| `ID_FRONT` \| `ID_BACK` \| `CERTIFICATE` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |
| `checkedAt` | time in UTC | yes | When an admin checked it. Null while it waits |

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

### CenterMediaResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `IMAGE` \| `VIDEO` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |
