# Language

Teacher app, design screen 11.5. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Choose a language: the names again, with the new `Accept-Language` | [`GET /api/grades/options`](#grades)<br>[`GET /api/subjects/options`](#subjects) |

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

## Fields of the answers

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |
