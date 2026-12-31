# New group, or edit a group

Teacher app, design screen 12.10 to 12.12. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The app sends every field when it saves, not only what changed.

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/profile`](#profile)<br>[`GET /api/me/teacher/places-and-prices`](#places)<br>[`GET /api/grades/options`](#grades)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Opens: choose one or more slots whose `group` is null | [`GET /api/me/teacher/seasons/{id}/slots`](#slots) |
| Next: students | [`POST /api/me/teacher/seasons/{id}/groups`](#group-new)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Save changes | [`PATCH /api/me/teacher/groups/{id}`](#group-save)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |
| Delete group | [`DELETE /api/me/teacher/groups/{id}`](#group-delete)<br>[`GET /api/me/teacher/seasons`](#seasons)<br>[`GET /api/me/teacher/seasons/{id}`](#season) |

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

<a id="slots"></a>

### List the slots of a season

`GET /api/me/teacher/seasons/{id}/slots`

Needs `MY_SEASONS_READ`. From Saturday. `group` is null while a slot is free. Only for a season of my own.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
GET /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/slots
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [SeasonSlotResponse](#seasonslotresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-22b2-7f02-9fcd-8a9e9340ef38",
      "day": "SATURDAY",
      "date": null,
      "startTime": "10:00",
      "minutes": 90,
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      }
    },
    {
      "id": "01a2c88e-22b2-7f3f-a5c3-a6ef26534e36",
      "day": "SATURDAY",
      "date": null,
      "startTime": "13:00",
      "minutes": 90,
      "group": {
        "id": "01a2c88e-22b4-7641-9004-cb252208bf49",
        "name": "Prep 3 Intensive"
      }
    }
  ],
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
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

<a id="group-save"></a>

### Update a group

`PATCH /api/me/teacher/groups/{id}`

Needs `MY_SEASONS_UPDATE`. Fields left out are not changed. When `slotIds` is sent, it replaces all of them, and slots left out are free again.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `name` | text | no | up to 100 characters |
| `grade` | text | no |  |
| `place` | `CENTER` \| `STUDENT_HOME` \| `TEACHER_HOME` \| `OTHER` | no |  |
| `centerId` | UUID | no | only for `CENTER` |
| `seats` | number | no | 1 to 500 |
| `slotIds` | list of UUID | no | at least one; at most 50; the full list; slots left out are free again |

```http
PATCH /api/me/teacher/groups/01a2c88e-2704-71ef-8079-64c81adac480
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "name": "Prep 3 B",
  "grade": "PREP_3",
  "place": "CENTER",
  "centerId": "01a2c88e-1b1b-758d-8b46-369e23ce7ace",
  "seats": 10,
  "slotIds": [
    "01a2c88e-26e9-79a1-b90f-ed9e04607ee2"
  ]
}
```

#### Response

Status 200: `data` is [GroupResponse](#groupresponse).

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
    "seats": 10,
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
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 400 | `GRADE_NOT_TAUGHT` | not in the teacher profile | Add this grade to your profile before creating a group for it |
| 400 | `PLACE_NOT_TAUGHT` | not in places and prices | Add this place to your places and prices before creating a group there |
| 400 | `INVALID_CENTER` | not one of their centers, or none sent and they have several | Choose centers from the list |
| 404 | `SLOT_NOT_FOUND` | one of `slotIds` is not a slot of this season | Slot not found in this season |
| 409 | `SLOT_TAKEN` | another group has one of the slots, or meets at that time in another season | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `GROUP_FULL` | fewer seats than students | There are not enough seats in this group |
| 409 | `STUDENT_OTHER_GRADE` | a student in it studies in another grade | A group can only have students of its own grade |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

<a id="group-delete"></a>

### Delete a group without students

`DELETE /api/me/teacher/groups/{id}`

Needs `MY_SEASONS_UPDATE`. Its slots are free again. Refused when it already had a session.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/groups/01a2c88e-2704-71ef-8079-64c81adac480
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
| 404 | `GROUP_NOT_FOUND` | no such group of this teacher | Group not found |
| 409 | `GROUP_HAS_STUDENTS` | remove its students first | This group has students, so it cannot be deleted. Remove or move them first |
| 409 | `GROUP_HAS_SESSIONS` | it was taught, so it stays in the history | This group already held sessions, so it stays in the history and cannot be deleted |
| 409 | `SEASON_OF_CENTER` | a center made it, so only the center can change it | This season belongs to the center, so only the center can change it and its groups |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "GROUP_NOT_FOUND",
  "message": "Group not found",
  "data": null,
  "errors": {}
}
```

## Fields of the answers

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

### SeasonSlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `group` | [GroupOption](#groupoption) | yes | null while the slot is free |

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

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |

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
