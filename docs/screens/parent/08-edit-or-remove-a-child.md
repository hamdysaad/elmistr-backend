# Edit or remove a child

Parent app, design screen 10.3 to 10.5. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/me/children`](#children)<br>[`GET /api/grades/options`](#grades) |
| Save | [`PATCH /api/me/children/{id}`](#child-save) |
| Remove | [`DELETE /api/me/children/{id}`](#child-delete) |

## Endpoints

<a id="children"></a>

### List, one page at a time

`GET /api/me/children`

Needs `MY_CHILDREN_READ`. `page` starts at 0 and `size` is at most 100. `sort` is a field name, optionally followed by `,asc` or `,desc`, such as `createdAt,desc`.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `search` | query | text | no |  |
| `grade` | query | text | no |  |
| `page` | query | number | no | 0 |
| `size` | query | number | no | 20 |
| `sort` | query | text | no |  |

```http
GET /api/me/children?page=0&size=100
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a [page](#page) of [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "id": "01a2c88e-1fd1-78dd-94ac-a26d96f0cbb6",
        "firstName": "Ziad",
        "lastName": "Hassan",
        "grade": "PREP_3",
        "schoolType": "LANGUAGES",
        "school": "Nile Language School"
      },
      {
        "id": "01a2c88e-1fd3-71a5-ab6a-7a3833e5de97",
        "firstName": "Malak",
        "lastName": "Hassan",
        "grade": "PRIMARY_5",
        "schoolType": "LANGUAGES",
        "school": "Nile Language School"
      }
    ],
    "page": 0,
    "size": 100,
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
| 400 | `INVALID_SORT` | a field that cannot be sorted by | This list cannot be sorted that way |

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

<a id="child-save"></a>

### Update

`PATCH /api/me/children/{id}`

Needs `MY_CHILDREN_UPDATE`. Fields left out are not changed. An empty `school` removes it.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | no | up to 75 characters |
| `lastName` | text | no | up to 75 characters |
| `grade` | text | no |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | no |  |
| `school` | text | no | up to 150 characters |

```http
PATCH /api/me/children/01a2c88e-28a2-7d26-a1d6-836a71e36454
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "grade": "PREP_2"
}
```

#### Response

Status 200: `data` is [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-28a2-7d26-a1d6-836a71e36454",
    "firstName": "Omar",
    "lastName": "Adel",
    "grade": "PREP_2",
    "schoolType": "LANGUAGES",
    "school": "Nile Language School"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 400 | `INVALID_GRADE` | unknown or not active | Choose a grade from the list |
| 409 | `CHILD_EXISTS` | another child of the user has this name | You already have a child with this name |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
  "data": null,
  "errors": {}
}
```

<a id="child-delete"></a>

### Remove a child

`DELETE /api/me/children/{id}`

Needs `MY_CHILDREN_DELETE`. The child also leaves their groups. An admin can restore the child.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | UUID | yes |  |

```http
DELETE /api/me/children/01a2c88e-28a2-7d26-a1d6-836a71e36454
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
| 404 | `CHILD_NOT_FOUND` | no such child of this user | Child not found |
| 409 | `STUDENT_HAS_BOOKING` | a booking is running: cancel it, or ask the teacher to end it | This student has a booking. Use its payments, or end it first |

For example, status 404:

```json
{
  "success": false,
  "code": "CHILD_NOT_FOUND",
  "message": "Child not found",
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

### ChildResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `firstName` | text | no |  |
| `lastName` | text | no |  |
| `grade` | text | no |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | yes |  |
| `school` | text | yes |  |

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |
