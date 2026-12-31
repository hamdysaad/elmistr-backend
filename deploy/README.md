# Dev server

| | Dev server | Local |
|---|---|---|
| Dashboard | <https://elmistr.158.101.238.166.sslip.io> | <http://localhost:4200> |
| API | <https://elmistr.158.101.238.166.sslip.io/api> | <http://localhost:8080/api> |
| Swagger | <https://elmistr.158.101.238.166.sslip.io/swagger-ui.html> | <http://localhost:8080/swagger-ui.html> |
| OpenAPI file (for Postman) | <https://elmistr.158.101.238.166.sslip.io/v3/api-docs> | <http://localhost:8080/v3/api-docs> |
| Health check | <https://elmistr.158.101.238.166.sslip.io/actuator/health> | <http://localhost:8080/actuator/health> |

`/api` is the base address for the endpoints listed in Swagger; it has no page of its own.

Every push to `dev` in either repository runs the tests and then deploys to one server, where nginx serves
the dashboard and passes `/api` to the backend. If a new backend release is not healthy within two minutes,
the previous one is put back.

| What | Where on the server |
|---|---|
| Releases (the live one, the previous one and a few older) | `/opt/elmistr/api`, `/opt/elmistr/web` |
| Settings and passwords | `/etc/elmistr.env` (root only) |
| Teacher documents, and images and videos of centers (private, **not backed up**) | `/var/lib/elmistr/files` |
| Service | `elmistr`, on `127.0.0.1:8081` |
| nginx sites | `/etc/nginx/sites-available/elmistr-http`, `elmistr-https` |
| Daily database backups, kept 14 days | `/var/backups/elmistr` (same server, so not safe against losing it) |

## Deploy by hand

To deploy `dev` again without a push, choose **Deploy dev** in the run menu of IntelliJ, or run `deploy/deploy-dev.sh`.
It deploys what is on GitHub, not your local changes. It needs the GitHub login of the repository's owner once:

```sh
env -u GITHUB_TOKEN -u GH_TOKEN gh auth login --hostname github.com --web
```

## Who can open it

Only listed internet addresses. Others get `403 Forbidden`.
To add yours, or when it has changed: `deploy/allow-me.sh`. To remove everyone else: `deploy/allow-me.sh only`.
The list is in `/etc/nginx/elmistr-allow.conf` on the server. Never open it to all while `OTP_FIXED_CODE` is on, unless every account is made up.

## Everyday commands

As the server's admin user:

```bash
sudo journalctl -u elmistr -n 100              # backend log
sudoedit /etc/elmistr.env                      # change settings, then:
sudo systemctl restart elmistr
sudo -u elmistr-deploy elmistr-release status
sudo -u elmistr-deploy elmistr-release rollback api   # or: web
```

On a development server, `OTP_FIXED_CODE=000000` in `/etc/elmistr.env` makes every code `000000`, and nothing is sent.
Without it, codes are sent as set in the dashboard under Settings, OTP. The keys saved there are encrypted with
`JWT_SECRET`, so enter them again if that changes.

Anyone can then sign in with any phone number that is not an admin's, so never set it in production.

A rollback does not undo database migrations.

How to log in to the server: [access-server.md](access-server.md).
All settings, and how to change them safely: [edit-settings.md](edit-settings.md).
The database, in the terminal or DataGrip: [connect-database.md](connect-database.md).

## New server

1. Install nginx, MySQL 8, certbot and Java 21 or newer. Open ports 80 and 443, and point a host name at it.
2. Create a key only for GitHub: `ssh-keygen -t ed25519 -f elmistr_ci -N ""`.
3. Copy this folder to the server and run `sudo ./setup-server.sh <host name> "<contents of elmistr_ci.pub>"`.
   It accepts the Let's Encrypt terms.
4. In both repositories create the environment `dev`, limited to the `dev` branch, with the secrets
   `DEPLOY_HOST`, `DEPLOY_SSH_KEY` and `DEPLOY_HOST_KEY` (`ssh-keyscan -t ed25519 <address>`) and the
   variable `DEPLOY_URL` (`https://<host name>`).

The GitHub key can only run `elmistr-release`; it cannot open a shell. After changing files in this folder,
copy them to the server and run `setup-server.sh` again: a push does not update them.
