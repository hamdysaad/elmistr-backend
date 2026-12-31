# Slots

Teacher app, design screen 5.4, 12.5 to 12.8. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The second step, after the season and before its groups. Several days with one time are one call with a slot for each day. Turning a slot off for new bookings (5.4) has no endpoint yet.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/teacher/seasons/{id}/slots`](#slots) |
| Add slots | [`POST /api/me/teacher/seasons/{id}/slots`](#slots-new) |
| Change a time | [`PUT /api/me/teacher/slots/{id}`](#slot-save) |
| Delete a free slot | [`DELETE /api/me/teacher/slots/{id}`](#slot-delete) |

## Endpoints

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

<a id="slots-new"></a>

### Add slots to a season

`POST /api/me/teacher/seasons/{id}/slots`

Needs `MY_SEASONS_UPDATE`. The times when I can teach. They are free until a group takes them. All are added, or none. `SLOT_EXISTS` is for a time that meets another free slot or two in the request, and `SLOT_TAKEN` names the group that already meets then. The answer has only the new slots, from Saturday and not in the order they were sent. Use each `id` in the `slotIds` of a group.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `slots` | list of `SlotRequest` | yes | at least one; at most 50 |

`SlotRequest`

| Field | Type | Required | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | for every week; send `day` or `date`, not both |
| `date` | date `2028-09-16` | no | for one lesson, inside the season |
| `startTime` | text | yes | `HH:mm`, Egypt time; must end by midnight |
| `minutes` | number | yes | 15 to 480 |

```http
POST /api/me/teacher/seasons/01a2c88e-2228-7574-aa4c-277a6dc015bd/slots
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "slots": [
    {
      "day": "THURSDAY",
      "startTime": "06:00",
      "minutes": 60
    },
    {
      "day": "SUNDAY",
      "startTime": "06:00",
      "minutes": 60
    }
  ]
}
```

#### Response

Status 201: `data` is a list of [SeasonSlotResponse](#seasonslotresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "01a2c88e-26e9-79a1-b90f-ed9e04607ee2",
      "day": "SUNDAY",
      "date": null,
      "startTime": "06:00",
      "minutes": 60,
      "group": null
    },
    {
      "id": "01a2c88e-26e9-78b8-8518-6ccd52fe580d",
      "day": "THURSDAY",
      "date": null,
      "startTime": "06:00",
      "minutes": 60,
      "group": null
    }
  ],
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SEASON_NOT_FOUND` | no such season of this teacher | Season not found |
| 400 | `INVALID_SLOT` | both or neither of `day` and `date`, outside the season, or past midnight | Choose either a day of the week or a date within the season, and a time that ends before midnight |
| 409 | `SLOT_EXISTS` | it meets another free slot, or two in the request meet | There is already a slot at this time |
| 409 | `SLOT_TAKEN` | names the group that already meets then | (Group name) already has a lesson at this time. Each group needs its own slot |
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

<a id="slot-save"></a>

### Change the time of a slot

`PUT /api/me/teacher/slots/{id}`

Needs `MY_SEASONS_UPDATE`. Also moves the group that meets then. Sessions that were held keep their time.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no | for every week; send `day` or `date`, not both |
| `date` | date `2028-09-16` | no | for one lesson, inside the season |
| `startTime` | text | yes | `HH:mm`, Egypt time; must end by midnight |
| `minutes` | number | yes | 15 to 480 |

```http
PUT /api/me/teacher/slots/01a2c88e-26e9-78b8-8518-6ccd52fe580d
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "day": "MONDAY",
  "startTime": "06:00",
  "minutes": 60
}
```

#### Response

Status 200: `data` is [SeasonSlotResponse](#seasonslotresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-26e9-78b8-8518-6ccd52fe580d",
    "day": "MONDAY",
    "date": null,
    "startTime": "06:00",
    "minutes": 60,
    "group": null
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `SLOT_NOT_FOUND` | no such slot of this teacher | Slot not found in this season |
| 400 | `INVALID_SLOT` | both or neither of `day` and `date`, outside the season, or past midnight | Choose either a day of the week or a date within the season, and a time that ends before midnight |
| 409 | `SLOT_EXISTS` | it meets another free slot, or two in the request meet | There is already a slot at this time |
| 409 | `SLOT_TAKEN` | names the group that already meets then | (Group name) already has a lesson at this time. Each group needs its own slot |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SLOT_NOT_FOUND",
  "message": "Slot not found in this season",
  "data": null,
  "errors": {}
}
```

<a id="slot-delete"></a>

### Delete a free slot

`DELETE /api/me/teacher/slots/{id}`

Needs `MY_SEASONS_UPDATE`. One that a group uses must be taken out of the group first.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/teacher/slots/01a2c88e-26e9-78b8-8518-6ccd52fe580d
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
| 404 | `SLOT_NOT_FOUND` | no such slot of this teacher | Slot not found in this season |
| 409 | `SLOT_IN_GROUP` | names the group that uses it | The group (Group name) meets at this time. Take the slot out of the group first |
| 409 | `SEASON_ENDED` | its last day has passed | This season has ended, so it can only be read |
| 409 | `PLAN_CHOOSE_GROUPS` | the plan ended and the teacher has not chosen which groups to keep | There are more students than the plan allows. First choose which groups to keep |
| 409 | `PLAN_GROUP_LOCKED` | not one of the groups that they kept | You did not keep this group, so it can only be changed with a bigger plan |

For example, status 404:

```json
{
  "success": false,
  "code": "SLOT_NOT_FOUND",
  "message": "Slot not found in this season",
  "data": null,
  "errors": {}
}
```

## Fields of the answers

### SeasonSlotResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `day` | `MONDAY` \| `TUESDAY` \| `WEDNESDAY` \| `THURSDAY` \| `FRIDAY` \| `SATURDAY` \| `SUNDAY` | no |  |
| `date` | date `2028-09-16` | yes | null for a weekly time |
| `startTime` | text | no |  |
| `minutes` | number | no |  |
| `group` | [GroupOption](#groupoption) | yes | null while the slot is free |

### GroupOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `name` | text | no |  |
