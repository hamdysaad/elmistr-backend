# ID and certificates

Teacher app, design screen 4.5. [All screens](../README.md) · [Rules for every call](../README.md#rules)

## Calls

| When | Endpoints |
|---|---|
| Shows what the app read at its start | [`GET /api/me/teacher/files`](#files)<br>[`GET /api/me/teacher/files/{id}`](#file) |
| Add a file | [`POST /api/me/teacher/files`](#upload) |
| Remove a certificate | [`DELETE /api/me/teacher/files/{id}`](#file-delete) |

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
      "id": "01a2c44d-ac34-72f5-a480-48b857944bc2",
      "kind": "PHOTO",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T00:15:54.420142Z",
      "checkedAt": null
    },
    {
      "id": "01a2c44d-ac3c-75d7-8b9e-084dd5ef76cc",
      "kind": "ID_FRONT",
      "contentType": "image/jpeg",
      "sizeBytes": 663,
      "uploadedAt": "2026-12-30T00:15:54.428326Z",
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
GET /api/me/teacher/files/01a2c44d-ac34-72f5-a480-48b857944bc2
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
    "id": "01a2c44d-ac34-72f5-a480-48b857944bc2",
    "kind": "PHOTO",
    "contentType": "image/jpeg",
    "sizeBytes": 663,
    "uploadedAt": "2026-12-30T00:15:54.420142Z",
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
DELETE /api/me/teacher/files/01a2c44d-ac42-76f9-bce7-a202d422b758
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
