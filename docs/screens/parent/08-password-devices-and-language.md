# Password, devices and language

Parent app, design screen 10.7 to 10.10. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Save password | [`PUT /api/me/password`](#password) |
| Opens the devices | [`GET /api/me/devices`](#devices) |
| Log out a device | [`DELETE /api/me/devices/{id}`](#device-out)<br>[`GET /api/me/devices`](#devices) |
| Choose a language: the names again, with the new `Accept-Language` | [`GET /api/grades/options`](#grades) |

## Endpoints

<a id="password"></a>

### Change my password

`PUT /api/me/password`

Any signed-in account. This device stays signed in.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `currentPassword` | text | no | required when `hasPassword` is true |
| `newPassword` | text | yes | at least 8 characters with a number |
| `logOutOtherDevices` | true or false | no | left out means `true` |

```http
PUT /api/me/password
Authorization: Bearer <accessToken>
Accept-Language: en
Content-Type: application/json

{
  "currentPassword": "secret-2027",
  "newPassword": "secret-2027",
  "logOutOtherDevices": false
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

| Status | Code | When | Text in English |
|---|---|---|---|
| 400 | `WRONG_PASSWORD` | `currentPassword` is wrong | The current password is not correct |

For example, status 400:

```json
{
  "success": false,
  "code": "WRONG_PASSWORD",
  "message": "The current password is not correct",
  "data": null,
  "errors": {}
}
```

<a id="devices"></a>

### List my signed-in devices

`GET /api/me/devices`

Any signed-in account. `current` marks this device.

#### Request

```http
GET /api/me/devices
Authorization: Bearer <accessToken>
Accept-Language: en
```

#### Response

Status 200: `data` is a list of [DeviceResponse](#deviceresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": [
    {
      "id": "aaa68196-367a-4120-bf08-0c990421146b",
      "name": "iPhone 17",
      "platform": "IOS",
      "osVersion": "19.1",
      "appVersion": "1.4.0",
      "signedInAt": "2026-12-30T18:29:57.875882Z",
      "lastUsedAt": "2026-12-30T18:29:57.887388Z",
      "current": true
    }
  ],
  "errors": {}
}
```

#### Errors

Only the [errors any call can give](../README.md#any-error).

<a id="device-out"></a>

### Sign out a device

`DELETE /api/me/devices/{id}`

Any signed-in account. It loses access within 15 minutes, when its access token expires.

#### Request

| Parameter | In | Type | Required | Default |
|---|---|---|---|---|
| `id` | path | text | yes |  |

```http
DELETE /api/me/devices/f468f929-6717-4723-b6d9-f68aeed973af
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
| 404 | `DEVICE_NOT_FOUND` | signed out already | This device is already signed out |

For example, status 404:

```json
{
  "success": false,
  "code": "DEVICE_NOT_FOUND",
  "message": "This device is already signed out",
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

## Fields of the answers

### DeviceResponse

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `id` | text | no |  |
| `name` | text | yes |  |
| `platform` | `ANDROID` \| `IOS` | yes | Null unless the sign-in was at `POST /api/auth/login/mobile` |
| `osVersion` | text | yes |  |
| `appVersion` | text | yes |  |
| `signedInAt` | time in UTC | yes |  |
| `lastUsedAt` | time in UTC | no |  |
| `current` | true or false | no | this device |

### CatalogOption

| Field | Type | Can be null | Notes |
|---|---|---|---|
| `code` | text | no |  |
| `name` | text | no | In the language of the request |
| `active` | true or false | no | When false, show it where it is already used but do not offer it |
