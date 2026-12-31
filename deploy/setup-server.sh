#!/usr/bin/env bash
# Prepares an Ubuntu 24.04 server that already has nginx, MySQL 8, certbot and Java 21 or newer.
# Safe to run again: it keeps the existing /etc/elmistr.env and database.
# Usage, from a copy of this folder on the server:
#   sudo ./setup-server.sh <host name> "<public deploy key>"
set -euo pipefail
host="${1:?host name}" key="${2:?public key}"
[[ "$host" =~ ^[a-z0-9.-]+$ ]] || { echo "invalid host name" >&2; exit 1; }
cd "$(dirname "$0")"

echo "== users and folders"
id elmistr >/dev/null 2>&1 || useradd --system --user-group --no-create-home --shell /usr/sbin/nologin elmistr
id elmistr-deploy >/dev/null 2>&1 || adduser --disabled-password --gecos "" elmistr-deploy
install -d -o elmistr-deploy -g elmistr-deploy /opt/elmistr/{api,web}{,/releases}
install -d -m 700 -o elmistr-deploy -g elmistr-deploy /home/elmistr-deploy/.ssh
echo "restrict,command=\"/usr/local/bin/elmistr-release --ssh\" $key" > /home/elmistr-deploy/.ssh/authorized_keys
chown elmistr-deploy: /home/elmistr-deploy/.ssh/authorized_keys
chmod 600 /home/elmistr-deploy/.ssh/authorized_keys
install -m 755 elmistr-release /usr/local/bin/elmistr-release
echo 'elmistr-deploy ALL=(root) NOPASSWD: /usr/bin/systemctl restart elmistr' > /etc/sudoers.d/elmistr
chmod 440 /etc/sudoers.d/elmistr
visudo -cqf /etc/sudoers.d/elmistr || { rm -f /etc/sudoers.d/elmistr; echo "bad sudoers file" >&2; exit 1; }

echo "== database and settings"
if [ ! -f /etc/elmistr.env ]; then
  password=$(openssl rand -hex 24)
  mysql <<SQL
CREATE DATABASE IF NOT EXISTS elmistr_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'elmistr'@'localhost';
ALTER USER 'elmistr'@'localhost' IDENTIFIED BY '$password';
GRANT ALL PRIVILEGES ON elmistr_db.* TO 'elmistr'@'localhost';
SQL
  (umask 077; cat > /etc/elmistr.env <<ENV
SERVER_ADDRESS=127.0.0.1
SERVER_PORT=8081
SERVER_FORWARD_HEADERS_STRATEGY=framework
DB_URL=jdbc:mysql://localhost:3306/elmistr_db
DB_USERNAME=elmistr
DB_PASSWORD=$password
JWT_SECRET=$(openssl rand -hex 48)
SUPER_ADMIN_EMAIL=superadmin@elmistr.local
SUPER_ADMIN_PASSWORD=$(openssl rand -hex 10)
SWAGGER_ENABLED=true
WHATSAPP_PHONE_NUMBER_ID=
WHATSAPP_ACCESS_TOKEN=
WHATSAPP_RESET_TEMPLATE=password_reset_code
WHATSAPP_LOG_CODES=false
OTP_FIXED_CODE=
MAIL_HOST=
MAIL_PORT=587
MAIL_USERNAME=
MAIL_PASSWORD=
MAIL_FROM_EMAIL=
MAIL_FROM_NAME=Elmistr
ENV
  )
fi
install -d -m 700 /var/backups/elmistr
install -m 755 db-backup /etc/cron.daily/elmistr-db-backup

echo "== service"
install -m 644 elmistr.service /etc/systemd/system/elmistr.service
systemctl daemon-reload
systemctl enable --quiet elmistr

echo "== nginx and certificate"
install -d /var/www/elmistr-acme
enable_site() {
  sed "s/@HOST@/$host/g" "nginx-$1.conf" > "/etc/nginx/sites-available/elmistr-$1"
  ln -sfn "/etc/nginx/sites-available/elmistr-$1" "/etc/nginx/sites-enabled/elmistr-$1"
  # A mistake here must not take down the other sites on this server.
  nginx -t -q || { rm -f "/etc/nginx/sites-enabled/elmistr-$1"; echo "nginx refused the $1 site" >&2; exit 1; }
  systemctl reload nginx
}
# Closed until allow-me.sh adds someone. An existing list stays.
[ -f /etc/nginx/elmistr-allow.conf ] || echo "deny all;" > /etc/nginx/elmistr-allow.conf
enable_site http
certbot certonly --webroot -w /var/www/elmistr-acme -d "$host" --non-interactive --agree-tos \
  --register-unsafely-without-email --keep-until-expiring --deploy-hook 'systemctl reload nginx'
enable_site https
echo "== done: https://$host"
