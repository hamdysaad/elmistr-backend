# Account

Teacher app, design screen 11.1. [All screens](../README.md) · [Rules for every call](../README.md#rules)

The phone forgets the tokens even when this call fails.

## Calls

| When | Endpoints |
|---|---|
| Log out | [`POST /api/auth/logout`](#logout) |

## Endpoints

<a id="logout"></a>

### Sign out by revoking the refresh token

`POST /api/auth/logout`

Public, no token. An unknown token is not an error.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `refreshToken` | text | yes | up to 200 characters |

```http
POST /api/auth/logout
Accept-Language: en
Content-Type: application/json

{
  "refreshToken": "..."
}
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

Only the [errors any call can give](../README.md#any-error).
