# Forgot password

Teacher app, design screen 2.3. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Send code | [`POST /api/auth/forgot-password`](#forgot) |

## Endpoints

<a id="forgot"></a>

### Send a password reset code

`POST /api/auth/forgot-password`

Public, no token. It goes to the phone number or the email of the account, as an admin decides. The answer is the same whether or not the account exists. The code lasts 10 minutes. Without a `channel` the first one that works is used. A chosen `channel` is the only one used. At most one is sent per minute and five per hour. Over the limit, the answer is still 202 but nothing is sent.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `identifier` | text | yes | up to 254 characters |
| `channel` | `WHATSAPP` \| `SMS` \| `EMAIL` | no |  |

```http
POST /api/auth/forgot-password
Accept-Language: en
Content-Type: application/json

{
  "identifier": "+201090000001"
}
```

#### Response

Status 202: `data` is null, and `message` is a text to show, in the language of the call.

```json
{
  "success": true,
  "code": null,
  "message": "If this account exists, a code is on its way to its phone number or email. If it does not arrive, wait a minute and try again",
  "data": null,
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `CHANNEL_UNAVAILABLE` | the chosen `channel` cannot send this code now | Codes cannot be sent this way right now. Choose another way |
| 503 | `CODES_UNAVAILABLE` | no channel that can send it is set up | Codes cannot be sent right now, please contact support |

For example, status 400:

```json
{
  "success": false,
  "code": "CHANNEL_UNAVAILABLE",
  "message": "Codes cannot be sent this way right now. Choose another way",
  "data": null,
  "errors": {}
}
```
