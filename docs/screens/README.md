# Endpoints of every screen

**Host (dev server):** `https://elmistr.158.101.238.166.sslip.io`

Put it before every path, for example `https://elmistr.158.101.238.166.sslip.io/api/auth/login/mobile`. To try the endpoints: [Swagger](https://elmistr.158.101.238.166.sslip.io/swagger-ui/index.html).

One file for each screen of `Elmistr-app-screens.pdf`. Each has everything that screen needs: when it calls what, the full request, the full response, the errors, and every field.

- **[Teacher app](#teacher-app)**: the screens that are built in `TeacherAssistantApp/lib/elmistr`.
- **[Parent app](#parent-app)**: the screens this backend can already serve. They are not built with it yet, so when they call what is a suggestion.
- **[What is missing](#missing)**: the screens without endpoints.

The fields come from the OpenAPI document of the backend, and the requests and responses are real calls with test data. The error examples are put together from the codes and texts of the backend. In examples, lists show at most two items, and tokens and passwords are replaced.

## Teacher app

| Screen | Design | Endpoints |
|---|---|---|
| [Start of the app](teacher/01-start-of-the-app.md) |  | `GET /api/me`<br>`GET /api/grades/options`<br>`GET /api/subjects/options`<br>`GET /api/me/teacher/profile`<br>`GET /api/me/teacher/places-and-prices`<br>`GET /api/me/teacher/files`<br>`GET /api/me/teacher/files/{id}`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}` |
| [Welcome](teacher/02-welcome.md) | 1.1 | None |
| [Create account](teacher/03-create-account.md) | 1.2 | `GET /api/subjects/options`<br>`POST /api/auth/codes` |
| [Confirm number](teacher/04-confirm-number.md) | 1.4 | `POST /api/auth/register/teacher`<br>`GET /api/auth/codes/channels`<br>`POST /api/auth/codes` |
| [Photo and ID](teacher/05-photo-and-id.md) | 1.5, 1.6 | `GET /api/me/teacher/files`<br>`GET /api/me/teacher/files/{id}`<br>`POST /api/me/teacher/files`<br>`DELETE /api/me/teacher/files/{id}`<br>`POST /api/me/teacher/review`<br>`GET /api/me/teacher/profile`<br>`GET /api/me/teacher/places-and-prices` |
| [Account under review](teacher/06-account-under-review.md) | 1.7 | `GET /api/me` |
| [Log in](teacher/07-log-in.md) | 2.1 | `POST /api/auth/login/mobile`<br>`POST /api/auth/codes` |
| [Log in with a code](teacher/08-log-in-with-a-code.md) | 2.2 | `POST /api/auth/login-with-code`<br>`GET /api/auth/codes/channels`<br>`POST /api/auth/codes` |
| [Forgot password](teacher/09-forgot-password.md) | 2.3 | `POST /api/auth/forgot-password` |
| [Reset code](teacher/10-reset-code.md) | 2.4 | `POST /api/auth/verify-reset-code`<br>`GET /api/auth/codes/channels`<br>`POST /api/auth/forgot-password` |
| [New password](teacher/11-new-password.md) | 2.5, 2.6 | `POST /api/auth/reset-password` |
| [Today](teacher/12-today.md) | 9.1 | `GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`GET /api/me` |
| [Inside a session](teacher/13-inside-a-session.md) | 8.2 to 8.9 | `GET /api/me/teacher/sessions/today`<br>`GET /api/me/teacher/sessions/{id}`<br>`POST /api/me/teacher/groups/{id}/sessions`<br>`PUT /api/me/teacher/sessions/{id}/attendance`<br>`PUT /api/me/teacher/sessions/{id}/quiz`<br>`PUT /api/me/teacher/sessions/{id}/behavior`<br>`PUT /api/me/teacher/sessions/{id}/homework`<br>`POST /api/me/teacher/sessions/{id}/end`<br>`PUT /api/me/teacher/sessions/{id}/report`<br>`DELETE /api/me/teacher/sessions/{id}` |
| [Requests](teacher/14-requests.md) | 3.2, 3.5, 3.13 to 3.15 | `GET /api/me/teacher/bookings`<br>`GET /api/me/teacher/bookings/{id}` |
| [My week](teacher/15-my-week.md) | 9.2 | `GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}` |
| [Groups](teacher/16-groups.md) | 6.1 | `GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`GET /api/grades/options` |
| [All students](teacher/17-all-students.md) | 6.2 | `GET /api/me/teacher/seasons`<br>`GET /api/grades/options`<br>`GET /api/me/teacher/seasons/{id}/students` |
| [Group](teacher/18-group.md) | 6.3, 6.4, 8.1, 14.2, 14.3 | `GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`GET /api/grades/options`<br>`GET /api/me/teacher/groups/{id}`<br>`GET /api/me/teacher/sessions`<br>`GET /api/me/teacher/sessions/{id}` |
| [Student in a group](teacher/19-student-in-a-group.md) | 6.7 | `GET /api/me/teacher/groups/{id}`<br>`PATCH /api/me/teacher/groups/{id}/students/{kind}/{studentId}`<br>`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`GET /api/me/teacher/payments`<br>`POST /api/me/teacher/groups/{groupId}/students/{kind}/{studentId}/booking`<br>`GET /api/me/teacher/students/{studentId}/attendance` |
| [Move a student](teacher/20-move-a-student.md) | 7.1, 7.2 | `GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`GET /api/me/teacher/groups/{id}`<br>`PUT /api/me/teacher/groups/{id}/students`<br>`DELETE /api/me/teacher/groups/{id}/students/{kind}/{studentId}` |
| [New student](teacher/21-new-student.md) | 6.5, 6.6, 12.14 to 12.16 | `POST /api/me/teacher/groups/{id}/students`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}` |
| [Seasons](teacher/22-seasons.md) | 12.1, 12.18 | `GET /api/me/teacher/seasons` |
| [Season](teacher/23-season.md) | 12.4, 12.9, 12.17, 14.1 | `GET /api/me/teacher/seasons/{id}`<br>`GET /api/me/teacher/seasons/{id}/slots` |
| [Saved session](teacher/24-saved-session.md) | 14.4 | `GET /api/me/teacher/sessions/{id}` |
| [New season, or change the dates](teacher/25-new-season-or-change-the-dates.md) | 12.2, 12.3 | `POST /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`PATCH /api/me/teacher/seasons/{id}`<br>`DELETE /api/me/teacher/seasons/{id}` |
| [Slots](teacher/26-slots.md) | 5.4, 12.5 to 12.8 | `GET /api/me/teacher/seasons/{id}/slots`<br>`POST /api/me/teacher/seasons/{id}/slots`<br>`PUT /api/me/teacher/slots/{id}`<br>`DELETE /api/me/teacher/slots/{id}` |
| [New group, or edit a group](teacher/27-new-group-or-edit-a-group.md) | 12.10 to 12.12 | `GET /api/me/teacher/profile`<br>`GET /api/me/teacher/places-and-prices`<br>`GET /api/grades/options`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}`<br>`GET /api/me/teacher/seasons/{id}/slots`<br>`POST /api/me/teacher/seasons/{id}/groups`<br>`PATCH /api/me/teacher/groups/{id}`<br>`DELETE /api/me/teacher/groups/{id}` |
| [Choose students](teacher/28-choose-students.md) | 12.13, 12.16 | `GET /api/grades/options`<br>`GET /api/me/teacher/groups/{id}`<br>`GET /api/me/teacher/seasons/{id}/students`<br>`PUT /api/me/teacher/groups/{id}/students`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}` |
| [Copy groups](teacher/29-copy-groups.md) | 13.1, 13.2, 13.4 | `GET /api/me/teacher/profile`<br>`GET /api/grades/options`<br>`GET /api/me/teacher/seasons/{id}`<br>`POST /api/me/teacher/seasons/{id}/slots`<br>`POST /api/me/teacher/seasons/{id}/groups`<br>`GET /api/me/teacher/groups/{id}`<br>`GET /api/me/teacher/seasons/{id}/students`<br>`PUT /api/me/teacher/groups/{id}/students`<br>`GET /api/me/teacher/seasons` |
| [My profile](teacher/30-my-profile.md) | 4.1 | `GET /api/me/teacher/profile`<br>`GET /api/me/teacher/places-and-prices`<br>`GET /api/me/teacher/files`<br>`GET /api/me/teacher/files/{id}`<br>`GET /api/grades/options`<br>`GET /api/subjects/options`<br>`PATCH /api/me/teacher/profile` |
| [Grades you teach](teacher/31-grades-you-teach.md) | 4.2 | `GET /api/me/teacher/profile`<br>`GET /api/grades/options`<br>`PATCH /api/me/teacher/profile`<br>`GET /api/me/teacher/places-and-prices` |
| [Profile photo](teacher/32-profile-photo.md) | 4.3 | `GET /api/me/teacher/files`<br>`GET /api/me/teacher/files/{id}`<br>`POST /api/me/teacher/files` |
| [Subjects](teacher/33-subjects.md) | 4.4 | `GET /api/me/teacher/profile`<br>`GET /api/subjects/options`<br>`PUT /api/me/subjects` |
| [ID and certificates](teacher/34-id-and-certificates.md) | 4.5 | `GET /api/me/teacher/files`<br>`GET /api/me/teacher/files/{id}`<br>`POST /api/me/teacher/files`<br>`DELETE /api/me/teacher/files/{id}` |
| [Places and prices](teacher/35-places-and-prices.md) | 5.1 to 5.3 | `GET /api/me/teacher/profile`<br>`GET /api/me/teacher/places-and-prices`<br>`GET /api/grades/options`<br>`GET /api/centers/options`<br>`PUT /api/me/teacher/places-and-prices`<br>`GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}` |
| [Weekly times](teacher/36-weekly-times.md) | 5.4 | `GET /api/me/teacher/seasons`<br>`GET /api/me/teacher/seasons/{id}` |
| [Account](teacher/37-account.md) | 11.1 | `POST /api/auth/logout` |
| [Your name](teacher/38-your-name.md) | 11.1 | `PATCH /api/me` |
| [Change your mobile number](teacher/39-change-your-mobile-number.md) | 11.1 | `POST /api/me/phone/code`<br>`GET /api/auth/codes/channels`<br>`PUT /api/me/phone` |
| [Change password](teacher/40-change-password.md) | 11.2, 11.3 | `PUT /api/me/password` |
| [Logged-in devices](teacher/41-logged-in-devices.md) | 11.4 | `GET /api/me/devices`<br>`DELETE /api/me/devices/{id}` |
| [Language](teacher/42-language.md) | 11.5 | `GET /api/grades/options`<br>`GET /api/subjects/options` |
| [Help](teacher/43-help.md) | 11.6 | None |
| [My plan](teacher/44-my-plan.md) | 15.1, 15.9, 15.14, 15.15, 15.18 to 15.20 | `GET /api/me/teacher/plan`<br>`GET /api/me/teacher/plan/payments` |
| [Choose a plan](teacher/45-choose-a-plan.md) | 3.11, 15.2 to 15.4, 15.11, 15.12 | `GET /api/me/teacher/plan`<br>`GET /api/me/teacher/plans` |
| [Choose the groups to keep](teacher/46-choose-the-groups-to-keep.md) | 15.16, 15.17 | `GET /api/me/teacher/plan`<br>`PUT /api/me/teacher/plan/groups` |
| [Answer a request](teacher/47-answer-a-request.md) | 3.3, 3.4, 3.6 to 3.12 | `GET /api/me/teacher/bookings/{id}`<br>`POST /api/me/teacher/bookings/{id}/accept`<br>`POST /api/me/teacher/seasons/{id}/groups`<br>`POST /api/me/teacher/bookings/{id}/offer`<br>`POST /api/me/teacher/bookings/{id}/decline` |
| [Earnings](teacher/48-earnings.md) | 7.6, 7.7, 10.1 to 10.3 | `GET /api/me/teacher/payments/totals`<br>`GET /api/me/teacher/payments`<br>`GET /api/me/teacher/refunds`<br>`POST /api/me/teacher/refunds/{id}/refunded` |
| [Payments of a student](teacher/49-payments-of-a-student.md) | 7.8, 7.9, 8.6, 10.4 to 10.6 | `GET /api/me/teacher/bookings/{id}`<br>`POST /api/me/teacher/payments/{id}/paid`<br>`DELETE /api/me/teacher/payments/{id}/paid`<br>`POST /api/me/teacher/payments/{id}/more-time`<br>`POST /api/me/teacher/payments/{id}/free-seat`<br>`POST /api/me/teacher/bookings/{id}/end` |
| [How parents pay me](teacher/50-how-parents-pay-me.md) | 16.1 to 16.3 | `GET /api/me/teacher/ways-to-pay`<br>`PUT /api/me/teacher/ways-to-pay`<br>`PUT /api/me/teacher/payout-account` |
| [Online money](teacher/51-online-money.md) | 16.4 | `GET /api/me/teacher/ways-to-pay`<br>`GET /api/me/teacher/online-payments` |
| [Pay for a plan](teacher/52-pay-for-a-plan.md) | 15.5 to 15.8, 15.10, 15.12, 15.13 | `GET /api/me/teacher/plan/stores`<br>`POST /api/me/teacher/plan/purchases`<br>`GET /api/me/teacher/plan/payments` |

## Parent app

| Screen | Design | Endpoints |
|---|---|---|
| [Create an account](parent/01-create-an-account.md) | 1.1 to 1.4 | `POST /api/auth/codes`<br>`POST /api/auth/register/user`<br>`GET /api/auth/codes/channels` |
| [Add your child](parent/02-add-your-child.md) | 1.5 to 1.7 | `GET /api/grades/options`<br>`POST /api/me/children` |
| [Log in](parent/03-log-in.md) | 2.1 to 2.6 | `POST /api/auth/login/mobile`<br>`POST /api/auth/codes`<br>`POST /api/auth/login-with-code` |
| [Reset password](parent/04-reset-password.md) | 2.1 to 2.6 | `POST /api/auth/forgot-password`<br>`GET /api/auth/codes/channels`<br>`POST /api/auth/verify-reset-code`<br>`POST /api/auth/reset-password` |
| [Child progress and session report](parent/05-child-progress-and-session-report.md) | 5.2, 5.4, 5.5 | `GET /api/me/children`<br>`GET /api/me/children/{id}/study-groups`<br>`GET /api/me/children/{id}/attendance` |
| [Children's timetable](parent/06-childrens-timetable.md) | 6.1 | `GET /api/me/children`<br>`GET /api/me/children/{id}/study-groups`<br>`GET /api/me/children/{id}/attendance` |
| [Account and details](parent/07-account-and-details.md) | 10.1, 10.2 | `GET /api/me`<br>`PATCH /api/me`<br>`POST /api/me/phone/code`<br>`PUT /api/me/phone`<br>`POST /api/auth/logout` |
| [Edit or remove a child](parent/08-edit-or-remove-a-child.md) | 10.3 to 10.5 | `GET /api/me/children`<br>`GET /api/grades/options`<br>`PATCH /api/me/children/{id}`<br>`DELETE /api/me/children/{id}` |
| [Password, devices and language](parent/09-password-devices-and-language.md) | 10.7 to 10.10 | `PUT /api/me/password`<br>`GET /api/me/devices`<br>`DELETE /api/me/devices/{id}`<br>`GET /api/grades/options` |
| [New school year](parent/10-new-school-year.md) | 11.1 to 11.3 | `GET /api/me/children`<br>`GET /api/grades/options`<br>`PATCH /api/me/children/{id}` |
| [Past years](parent/11-past-years.md) | 11.6 | `GET /api/me/children`<br>`GET /api/me/children/{id}/study-groups`<br>`GET /api/me/children/{id}/attendance` |
| [Book a teacher](parent/12-book-a-teacher.md) | 4.1 to 4.4, 4.9, 4.10 | `GET /api/me/bookings/options/{teacherId}`<br>`POST /api/me/bookings/quote`<br>`POST /api/me/bookings` |
| [My bookings](parent/13-my-bookings.md) | 4.5, 4.6, 4.11 to 4.13 | `GET /api/me/bookings`<br>`GET /api/me/bookings/{id}`<br>`POST /api/me/bookings/{id}/accept-offer`<br>`POST /api/me/bookings/{id}/cancel` |
| [Payments and refunds](parent/14-payments-and-refunds.md) | 5.3, 7.3, 7.4, 9.1, 9.6, 9.8 | `GET /api/me/payments/totals`<br>`GET /api/me/payments`<br>`GET /api/me/refunds`<br>`GET /api/me/bookings/{id}`<br>`PUT /api/me/refunds/{id}` |
| [Pay online](parent/15-pay-online.md) | 4.7, 4.8, 4.14, 4.15, 9.7 | `GET /api/me/payments/ways`<br>`GET /api/me/bookings/{id}`<br>`POST /api/me/payments/{id}/online`<br>`GET /api/me/online-payments/{id}` |
| [Find a teacher](parent/16-find-a-teacher.md) | 3.1 to 3.4, 3.6, 3.7 | `GET /api/teachers`<br>`GET /api/teachers/{id}/photo`<br>`GET /api/teachers/{id}` |

<a id="rules"></a>

## Seasons and sessions

- A **season** is a period with a first and a last day, such as a school year. `SAVED` means that it has ended.
- A **slot** is a time in a season when the teacher can teach: every week, or on one date. It is free until a group takes it.
- A **group** belongs to a season and has one or more of its slots, and students.
- A **session** is one lesson of a slot. The teacher starts it on its day, does the activities inside it and ends it. It keeps the names, prices and time of that day.
- A season belongs to a teacher or to a center. A teacher makes their own and sees no others, except those where a center gave them a group. Those have a `center`, show only the teacher's own groups, and can only be changed by the center, in the dashboard. The teacher gives the lessons.

**The flow for a teacher**

| Step | What the teacher does | Call |
|---|---|---|
| 1 | Creates a season with a start and an end date | `POST /api/me/teacher/seasons` |
| 2 | Adds slots to the season | `POST /api/me/teacher/seasons/{id}/slots` |
| 3 | Creates a group in the season with one or more free slots | `POST /api/me/teacher/seasons/{id}/groups` |
| 4 | Puts students in the group | `PUT /api/me/teacher/groups/{id}/students` |
| 5 | On the day, starts a session in the group | `POST /api/me/teacher/groups/{id}/sessions` |
| 6 | Takes attendance inside the session | `PUT /api/me/teacher/sessions/{id}/attendance` |
| 7 | Notes quiz marks out of 10 | `PUT /api/me/teacher/sessions/{id}/quiz` |
| 8 | Notes behavior and who did the homework | `PUT /api/me/teacher/sessions/{id}/behavior`<br>`PUT /api/me/teacher/sessions/{id}/homework` |
| 9 | Ends the session | `POST /api/me/teacher/sessions/{id}/end` |
| 10 | Sends the report to the parents | `PUT /api/me/teacher/sessions/{id}/report` |

Steps 6 to 8 can be in any order. Ending needs the attendance of every student. After the end, attendance, marks, behavior, homework and the report can still be corrected until the season ends. Parents pay for bookings in cash, which the teacher marks, or online, which is marked by itself.

> **Added on 31 December 2026.** [My plan](teacher/44-my-plan.md): how many students a teacher can have in their own groups, and what happens after a plan has ended. Groups of centers are never counted. The limits are switched off until an admin turns them on, and the new `PLAN_...` errors do not come before that.
>
> **Also added on 31 December 2026.** [Requests](teacher/14-requests.md) of parents, with [answers](teacher/47-answer-a-request.md), [payments](teacher/49-payments-of-a-student.md) and [refunds](teacher/48-earnings.md).
>
> **Also added on 31 December 2026.** [Buying a plan](teacher/52-pay-for-a-plan.md#plan-buy) in Google Play or the App Store, with [receipts](teacher/52-pay-for-a-plan.md#plan-payments).
>
> **Also added on 31 December 2026.** [How parents pay](teacher/50-how-parents-pay-me.md): in cash, online or both. Bookings have `payWith` and `payBy`, and payments have `online`. A student whose parent chose online is in the group after accepting, but leaves it by itself (`NOT_PAID`) when nothing is paid by `payBy`: 48 hours, and never after the first lesson starts.

> **Also changed on 31 December 2026.** One phone number or email can have two accounts: one of a teacher and one of a user, each with its own password. So the apps send their `role`, `TEACHER` or `USER`, with `POST /api/auth/codes` for `LOGIN`, `POST /api/auth/login-with-code`, `POST /api/auth/forgot-password` and `POST /api/auth/verify-reset-code` and `POST /api/auth/social`, like they already do with `POST /api/auth/login/mobile`. Without it, the account of the teacher comes first.

> **Also added on 31 December 2026.** Notes on each student in a session: [behavior](teacher/13-inside-a-session.md#behavior-save) takes a `note`, and [homework](teacher/13-inside-a-session.md#homework-save) a `status` and a `note`. Answers have them as `behaviorNote`, `homeworkStatus` and `homeworkNote`. Parents see them with the report. The `note` of the attendance stays for the teacher only, and `parentNote` is the one in the report.

> **Changed on 30 December 2026.** What was called a session is now a season: `/api/me/teacher/sessions` became `/api/me/teacher/seasons`, `session` and `sessionId` in answers became `season` and `seasonId`, and the error codes changed the same way. The old paths now mean lessons. A group is now created with `slotIds` instead of `slots`. The teacher app as built still uses the old names and does not work with this version until it is changed.

## Rules for every call

| | |
|---|---|
| Address | `https://elmistr.158.101.238.166.sslip.io` (dev). There is no production address yet. |
| Body | JSON, except the file upload |
| `Authorization` | `Bearer <accessToken>` on every call that is not public |
| `Accept-Language` | `ar` or `en`. Changes `message`, and the names of grades and subjects |
| Dates | `2028-09-16`. Lesson times are Egypt time, and other times are UTC |
| Ids | UUIDs, sent as text. Treat them as unknown text: do not count with them or read a time from them |
| Phone numbers | `01012345678` or with the country code. Answers have the country code |
| One-time codes | By WhatsApp, SMS or email, as an admin has set it. Only codes to log in or reset a password can go by email. A server with `OTP_FIXED_CODE=000000` (development only) sends nothing, and every code is `000000`. A code must still be asked for first, at most once a minute. Admins cannot use it |

**Base response.** Every answer has the same five fields, except a file download.

| Field | When it worked | When it failed |
|---|---|---|
| `success` | `true` | `false` |
| `code` | `null` | which error it is; decide with this, never with the text |
| `message` | `null`, or a text to show | a text to show, in the language of the call |
| `data` | what was asked for, or `null` | `null` |
| `errors` | `{}` | for `VALIDATION_FAILED`, the problem with each field |

An error:

```json
{
  "success": false,
  "code": "SLOT_TAKEN",
  "message": "Prep 3 B already has a lesson at this time. Each group needs its own slot",
  "data": null,
  "errors": {}
}
```

An error in the fields:

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are not valid",
  "data": null,
  "errors": {
    "acceptTerms": "must be accepted to create an account",
    "firstName": "is required",
    "password": "must be at least 8 characters with a number, and not too long"
  }
}
```

**Signing in.** The access token lasts 15 minutes and the refresh token 30 days. When a call answers 401, the app [renews the tokens](#refresh) once and sends the call again. When the renewal is refused, the app signs out. When it cannot reach the server, the app stays signed in.

<a id="any-error"></a>

**Errors any call can give**, which the screens do not repeat:

| Status | Code | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | a field is missing or not valid |
| 400 | `MALFORMED_REQUEST`, `INVALID_PARAMETER` | the body or a parameter cannot be read |
| 401 | `AUTHENTICATION_REQUIRED`, `INVALID_ACCESS_TOKEN` | no token, or an old one |
| 403 | `ACCESS_DENIED` | the account does not have the permission |
| 500 | `INTERNAL_ERROR` | a fault in the server |

A teacher or parent has every permission named below by default, also before approval. An admin can change that.

<a id="refresh"></a>

### Exchange a refresh token for new tokens

`POST /api/auth/refresh`

Public, no token. Each refresh token works once. When the answer got lost, the same one can be sent again within 30 seconds. Using it later ends all of the user's sessions. Save both new tokens. Send one refresh at a time.

#### Request

Body:

| Field | Type | Required | Notes |
|---|---|---|---|
| `refreshToken` | text | yes | up to 200 characters |

```http
POST /api/auth/refresh
Accept-Language: en
Content-Type: application/json

{
  "refreshToken": "..."
}
```

#### Response

Status 200: `data` is the same as for [log in with a code](teacher/08-log-in-with-a-code.md#authresponse).

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "user": {
      "id": "01a2c88e-1c1a-787a-b6a5-103b70db7ecb",
      "firstName": "Hala",
      "lastName": "Mostafa",
      "fullName": "Hala Mostafa",
      "email": "teacher1@example.com",
      "emailVerified": false,
      "phone": "+447700900100",
      "phoneVerified": true,
      "hasPassword": true,
      "invited": false,
      "status": "ACTIVE",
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
        "MATH",
        "PHYSICS"
      ],
      "teachingPlaces": [
        "CENTER",
        "STUDENT_HOME"
      ],
      "managedCenterId": null,
      "reviewRequestedAt": "2026-12-30T20:04:46.340697Z",
      "rejectionReason": null,
      "passwordChangedAt": "2026-12-30T20:04:46.232546Z",
      "createdAt": "2026-12-30T20:04:46.234563Z"
    },
    "tokens": {
      "accessToken": "...",
      "refreshToken": "...",
      "expiresInSeconds": 900,
      "tokenType": "Bearer"
    }
  },
  "errors": {}
}
```

#### Errors

| Status | Code | When | Text in English |
|---|---|---|---|
| 401 | `INVALID_REFRESH_TOKEN` | used, expired or signed out: show the login screen | Your session has ended, please sign in again |
| 403 | `ACCOUNT_SUSPENDED` | an admin suspended the account | This account is suspended |

For example, status 401:

```json
{
  "success": false,
  "code": "INVALID_REFRESH_TOKEN",
  "message": "Your session has ended, please sign in again",
  "data": null,
  "errors": {}
}
```

<a id="missing"></a>

## What is missing

Screens of the design that this backend cannot serve yet. No paths are proposed here, because their rules have to be decided first.

### Missing for the teacher app

| Design | Screen | What the backend needs |
|---|---|---|
| 1.3 | Terms and privacy | The text of the terms. The app only links to the privacy policy |
| 3.1 | Notifications | A list of notifications, and push messages. Nobody is told about a new request, an answer or a payment yet |
| 3.4, 3.7 | Undo an answer | Undoing after accepting or declining. Answering requests works |
| 4.6 | Ratings and comments | Ratings with replies |
| 5.4 | Slots of the season | Turning one off for new bookings. The slots, their groups and free seats work |
| 5.5, 5.6 | Days off | Days off, and what happens to their lessons |
| 6.7 | Student record | Comments of the parent. Payments, attendance, marks and behavior work |
| 6.8 | Messages | Messages between teacher and parent |
| 7.3 to 7.5 | Move to a place with another price | The price difference, and the parent's approval. A student with a booking can only move to a group with the same grade, place and number of lessons a week |
| 6.3, 8.1, 8.6 | Payment for each session | Who paid, inside the session itself. A booking has payments for one or more sessions |
| 9.3 to 9.6 | Move or cancel a session | A change to one planned session of a weekly slot |
| 10.4, 10.5 | Reminders | Reminding parents to pay |
| 16.1, 16.4 | Online money | The fee of the payment company, and which money is on the way. The rest works |
| 15.14 | Plan ends soon | A message 7 days before the end |
| 11.1 | Delete my account | Deleting one's own account. The app stores require it |
| 11.7 | Report a problem | Sending a problem to support. The app opens phone and WhatsApp instead |
| 13.6 | Copy more students than the plan holds | Leaving out a group. Adding too many is refused with `PLAN_FULL` |
| 13.3, 13.5 | Invite parents, who is joining | Invitations to the next season, with answers and a last day |
| 14.1, 14.2 | Season history | The money of one season, and which sessions are in which term. The rest works |

### Missing for the parent app

The parent app has not been moved to this backend, so this compares only the design with the endpoints that exist.

| Design | Screens | Backend today |
|---|---|---|
| 1.1 to 1.4 | Create an account | Ready: `POST /api/auth/codes`, `POST /api/auth/register/user`. The text of the terms is missing |
| 1.5 to 1.7 | Add your child | Ready: `POST /api/me/children`, `GET /api/grades/options` |
| 2.1 to 2.6 | Log in and reset password | Ready: the same calls as the teacher app |
| 3.1 to 3.4, 3.6, 3.7 | Find a teacher | Ready: `GET /api/teachers`, `GET /api/teachers/{id}`. Missing: ratings |
| 3.5 | Ratings and comments | Missing |
| 4.1 to 4.15 | Book and pay | Ready: `/api/me/bookings`, `POST /api/me/payments/{id}/online`. Missing: undoing a cancelled request, and the first day that the parent chooses |
| 5.1, 5.3, 5.6, 5.7 | Follow the child | Missing: notifications, comments and messages. The payments (5.3) are ready: `GET /api/me/payments` |
| 5.2, 5.4, 5.5 | Child progress, session report | Ready: `GET /api/me/children/{id}/attendance`, except whether it is paid |
| 6.1 | Children's timetable | Can be built: `GET /api/me/children/{id}/study-groups` has the lesson times, and `GET /api/me/children/{id}/attendance` who came |
| 6.2, 6.3 | Tell about an absence | Missing |
| 7.1, 7.2 | Approve a move | Missing |
| 7.3, 7.4 | Refund from the teacher | Ready: `GET /api/me/refunds`, `PUT /api/me/refunds/{id}` |
| 8.1, 8.2 | Rate the teacher | Missing |
| 9.1, 9.2, 9.6 to 9.8 | Payments and receipts | Ready: `GET /api/me/payments`, `GET /api/me/payments/totals`, `GET /api/me/refunds` |
| 9.3 | Can’t take new payments | Partly: starting an online payment is refused with `PAYMENT_WAY_OFF` |
| 9.4, 9.5 | A session that did not happen | Missing |
| 10.1, 10.2 | Account and details | Ready: `GET` and `PATCH /api/me`. The number changes as in the teacher app. Notification choices are missing |
| 10.3 to 10.5 | Edit or remove a child | Ready: `PATCH` and `DELETE /api/me/children/{id}` |
| 10.6 | Saved teachers | Missing. `GET /api/me/memberships` gives the teachers they learn with |
| 10.7 to 10.10 | Password, devices, language | Ready: the same calls as the teacher app |
| 10.11, 10.12 | Help, report a problem | Missing: sending a problem |
| 10.13 | Delete account | Missing. The app stores require it |
| 11.1 to 11.3 | New school year | Can be built: one `PATCH /api/me/children/{id}` for each child |
| 11.4, 11.5 | Keep the seat | Missing |
| 11.6 | Past years | Partly: `study-groups` and `attendance` include seasons that have ended. The payments are in `GET /api/me/payments` |
