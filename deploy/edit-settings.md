# Change the settings

The backend reads its settings when it starts, so restart it after every change.

waha@127.0.0.1::3306

| | Dev server | Local |
|---|---|---|
| File | `/etc/elmistr.env` (root only) | `.env` in the project folder |
| Not there yet? | `setup-server.sh` creates it | `cp .env.example .env` |
| Restart | `sudo systemctl restart elmistr` | Stop and run it again in the IDE |

Write one `NAME=value` on each line, without quotes and without spaces around `=`. A line that starts with `#` is a note.

**These files hold passwords. Never commit them, and never paste them into a chat, an issue or a pull request.**

## On the dev server

### 1. Connect

With the admin user of the server and your own SSH key. The key that GitHub uses cannot open a shell.

```bash
ssh ubuntu@158.101.238.166
```

No access yet? See [access-server.md](access-server.md).

### 2. Read

```bash
sudo grep '^OTP_FIXED_CODE=' /etc/elmistr.env    # one setting
sudo cut -d= -f1 /etc/elmistr.env                # only the names, safe to share
sudo cat /etc/elmistr.env                        # everything, with the passwords
```

### 3. Change

```bash
sudo cp -p /etc/elmistr.env /etc/elmistr.env.bak
sudoedit /etc/elmistr.env
```

Change the line if the setting is already there, or else add one. In `nano`, save with `Ctrl+O` and `Enter`, and leave with `Ctrl+X`.

### 4. Restart and check

```bash
sudo systemctl restart elmistr
sudo systemctl status elmistr --no-pager
curl -s http://127.0.0.1:8081/actuator/health    # {"status":"UP"} after a short wait
```

### If it does not start

Read the reason, or put the old file back:

```bash
sudo journalctl -u elmistr -n 100 --no-pager
sudo cp -p /etc/elmistr.env.bak /etc/elmistr.env && sudo systemctl restart elmistr
```

`Read-only file system` in the log means that the service file on the server is older than [elmistr.service](elmistr.service),
which gives the backend its folder for uploads. A push does not update it. Copy it from your computer:

```bash
scp deploy/elmistr.service ubuntu@158.101.238.166:/tmp/
ssh ubuntu@158.101.238.166 "sudo install -m 644 /tmp/elmistr.service /etc/systemd/system/ && sudo systemctl daemon-reload && sudo systemctl restart elmistr"
```

When all is well, remove the copy, because it holds the passwords too: `sudo rm /etc/elmistr.env.bak`

## The settings

### Be careful with these

| Setting | What it does | When you change it |
|---|---|---|
| `JWT_SECRET` | Signs the logins, and encrypts the provider keys saved in the dashboard. At least 32 characters | Everyone has to log in again, and the keys in Settings, OTP and Settings, Payments have to be entered again. |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | The MySQL database | They must match MySQL, or the backend does not start |
| `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD` | The first super admin | Only used while there is no super admin. **It does not change the password of one that exists** |
| `SERVER_ADDRESS`, `SERVER_PORT`, `SERVER_FORWARD_HEADERS_STRATEGY` | Where the backend listens | On the server nginx expects `127.0.0.1` and `8081`, so leave them |

### One-time codes

Real codes are best set up in the dashboard under Settings, OTP. The `WHATSAPP_` and `MAIL_` settings are only used while their channel has no provider switched on there.

| Setting | What it does |
|---|---|
| `OTP_FIXED_CODE` | Six digits, such as `000000`. Every code is then this one and nothing is sent. Empty: off |
| `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ACCESS_TOKEN` | The account in Meta's WhatsApp Manager |
| `WHATSAPP_RESET_TEMPLATE` | The approved template for codes |
| `WHATSAPP_INVITATION_TEMPLATE` | The approved template that invites parents. Empty: no invitations |
| `WHATSAPP_LOG_CODES` | `true` writes WhatsApp codes to the log and does not send them. Development only |
| `MAIL_HOST`, `MAIL_PORT` | The mail server, such as `smtp.gmail.com` and `587` |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Its account. For Gmail the password is an app password |
| `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME` | The sender that people see. Without an email the user name is used |

> With `OTP_FIXED_CODE` on, anyone who knows the phone number of a user can log in as them. Admin accounts are protected.
> Use it only with test data, and never in production.

### The rest

| Setting | What it does |
|---|---|
| `GOOGLE_CLIENT_IDS`, `APPLE_CLIENT_IDS` | Login with Google and Apple. Separate several with commas. Empty: off |
| `FACEBOOK_APP_ID`, `FACEBOOK_APP_SECRET` | Login with Facebook. Empty: off |
| `PUBLIC_URL` | The address of the server, such as `https://elmistr.158.101.238.166.sslip.io`. Payment gateways report to it, so parents cannot pay online without it. The gateways and their keys are in the dashboard, under Settings, Payments |
| `GOOGLE_MAPS_API_KEY` | The map of teachers in the dashboard. A key for Google's Maps JavaScript API. Browsers can see it, so restrict it in Google Cloud to the website `https://elmistr.158.101.238.166.sslip.io/*` and to that API. Empty: no map |
| `SWAGGER_ENABLED` | `false` hides the API docs. Do that in production |
| `TEST_DATA_PASSWORD` | A password here creates test teachers, users and children once, at the next start. Development only |

## Example: turn the fixed code on and off

1. `sudoedit /etc/elmistr.env`
2. Set `OTP_FIXED_CODE=000000`. To turn it off, leave it empty: `OTP_FIXED_CODE=`
3. `sudo systemctl restart elmistr`
