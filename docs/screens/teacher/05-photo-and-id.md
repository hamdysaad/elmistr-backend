# Photo and ID

Teacher app, design screen 1.5, 1.6. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Shown while `status` is `PENDING_APPROVAL` and `reviewRequestedAt` is null. When `rejectionReason` is there, it shows at the top.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file) |
| Take or choose a file | [`POST /api/me/teacher/files`](#upload) |
| Remove a certificate | [`DELETE /api/me/teacher/files/{id}`](#file-delete) |
| Send for review | [`POST /api/me/teacher/review`](#review)<br>[`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file) |

## Endpoints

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

<a id="upload"></a>

### Upload my photo, a side of my ID or a certificate

`POST /api/me/teacher/files`

Needs `MY_DOCUMENTS_UPDATE`. JPEG or PNG up to 10 MB; a certificate can also be a PDF. A new photo or ID replaces the old one, and up to five certificates are kept. After approval a checked ID cannot change, and new certificates wait for an admin to check them. Changing the ID or certificates during a review means sending it again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `kind` | query | `PHOTO` \| `ID_FRONT` \| `ID_BACK` \| `CERTIFICATE` | yes |  |

Body: `multipart/form-data` with one part, `file`.

```http
POST /api/me/teacher/files?kind=PHOTO
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: multipart/form-data; boundary=XX

--XX
Content-Disposition: form-data; name="file"; filename="me.jpg"
Content-Type: image/jpeg

(the bytes)
--XX--
```

#### Response

Status 201: `data` is [TeacherFileResponse](#teacherfileresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-2519-7662-98e2-739f95ba39ea",
    "kind": "PHOTO",
    "contentType": "image/jpeg",
    "sizeBytes": 663,
    "uploadedAt": "2026-12-30T20:04:48.537354Z",
    "checkedAt": null
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_FILE` | not a readable JPEG or PNG, or a PDF that is not a certificate | Use a JPEG or PNG image. A certificate can also be a PDF |
| 413 | `FILE_TOO_LARGE` | over 10 MB | The file is too large. Images and documents can be up to 10 MB, and videos up to 50 MB |
| 409 | `TOO_MANY_CERTIFICATES` | there are five | You can add up to five certificates. Remove one first |
| 409 | `ALREADY_APPROVED` | a checked ID after approval | Your account is already approved, please contact support to change your documents |

For example, status 400:

```json
{
  "success": false,
  "code": "INVALID_FILE",
  "message": "Use a JPEG or PNG image. A certificate can also be a PDF",
  "data": null,
  "errors": {}
}
```

<a id="file-delete"></a>

### Remove a certificate

`DELETE /api/me/teacher/files/{id}`

Needs `MY_DOCUMENTS_UPDATE`. The photo and ID can only be replaced.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/files/01a2c88e-2526-7ce1-a950-b0ff4c579691
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is null.

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `FILE_NOT_FOUND` | no such certificate; also for the photo and ID | File not found |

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

<a id="review"></a>

### Send my account for review

`POST /api/me/teacher/review`

Needs `MY_DOCUMENTS_UPDATE`. Needs a photo and both sides of the ID; a certificate is optional. Sets `reviewRequestedAt` on the account. `places` replaces the places of the teacher. A place that stays keeps its details and prices.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `places` | list of `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | yes | at least one |

```http
POST /api/me/teacher/review
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "places": [
    "CENTER",
    "STUDENT_HOME"
  ]
}
```

#### Response

Status 200: `data` is [UserResponse](#userresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-24e2-7dd2-935c-7629d1d312b1",
    "firstName": "Mariam",
    "lastName": "Adel",
    "fullName": "Mariam Adel",
    "email": null,
    "emailVerified": false,
    "phone": "+201090000001",
    "phoneVerified": true,
    "hasPassword": true,
    "invited": false,
    "status": "PENDING_APPROVAL",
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
      "MATH"
    ],
    "teachingPlaces": [
      "CENTER",
      "STUDENT_HOME"
    ],
    "managedCenterId": null,
    "reviewRequestedAt": "2026-12-30T20:04:48.575631Z",
    "rejectionReason": null,
    "passwordChangedAt": "2026-12-30T20:04:48.481931Z",
    "createdAt": "2026-12-30T20:04:48.482897Z"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `PHOTO_AND_ID_REQUIRED` | the photo or a side of the ID is missing | Add your photo and both sides of your ID first |
| 409 | `ALREADY_APPROVED` | the account is active | Your account is already approved, please contact support to change your documents |

For example, status 400:

```json
{
  "success": false,
  "code": "PHOTO_AND_ID_REQUIRED",
  "message": "Add your photo and both sides of your ID first",
  "data": null,
  "errors": {}
}
```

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

## Fields of the answers

### TeacherFileResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `kind` | `PHOTO` \| `ID_FRONT` \| `ID_BACK` \| `CERTIFICATE` | no |  |
| `contentType` | text | no |  |
| `sizeBytes` | number | no |  |
| `uploadedAt` | time in UTC | no |  |
| `checkedAt` | time in UTC | yes | When an admin checked it. Null while it waits |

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
