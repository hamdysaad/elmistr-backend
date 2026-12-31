# Add your child

Parent app, design screen 1.5 to 1.7. [All screens](../README.md) · [Rules for every call](../README.md#rules)

Offer only grades with `active` true.

## Calls

| When | Endpoints |
|---|---|
| Opens | [`GET /api/grades/options`](#grades) |
| Save the child | [`POST /api/me/children`](#child-new) |

## Endpoints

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

<a id="child-new"></a>

### Create

`POST /api/me/children`

Needs `MY_CHILDREN_CREATE`.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `firstName` | text | yes | up to 75 characters |
| `lastName` | text | yes | up to 75 characters |
| `grade` | text | yes |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | yes |  |
| `school` | text | no | up to 150 characters |

```http
POST /api/me/children
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "firstName": "Omar",
  "lastName": "Adel",
  "grade": "PREP_1",
  "schoolType": "LANGUAGES",
  "school": "Nile Language School"
}
```

#### Response

Status 201: `data` is [ChildResponse](#childresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "id": "01a2c88e-28a2-7d26-a1d6-836a71e36454",
    "firstName": "Omar",
    "lastName": "Adel",
    "grade": "PREP_1",
    "schoolType": "LANGUAGES",
    "school": "Nile Language School"
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `INVALID_GRADE` | unknown or not active | Choose a grade from the list |
| 409 | `CHILD_EXISTS` | the user already has a child with this name | You already have a child with this name |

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

## Fields of the answers

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |

### ChildResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | UUID | no |  |
| `firstName` | text | no |  |
| `lastName` | text | no |  |
| `grade` | text | no |  |
| `schoolType` | `ARABIC` \| `LANGUAGES` \| `INTERNATIONAL` \| `AZHAR` | yes |  |
| `school` | text | yes |  |
