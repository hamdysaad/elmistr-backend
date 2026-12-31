#!/usr/bin/env bash
# Lets only listed internet addresses open the dev server.
# Adds the address of this computer. Run it again when your address changes; SSH keeps working from everywhere.
#   deploy/allow-me.sh            add this address
#   deploy/allow-me.sh only       remove all others too
set -euo pipefail
server=${SERVER:-ubuntu@158.101.238.166}
mode=${1:-add}
[ "$mode" = add ] || [ "$mode" = only ] || { echo "Use: $0 [only]"; exit 1; }

ssh -o BatchMode=yes -o ConnectTimeout=20 "$server" 'sudo bash -s "${SSH_CONNECTION%% *}" '"$mode" <<'REMOTE'
set -euo pipefail
ip=$1 mode=$2
list=/etc/nginx/elmistr-allow.conf site=/etc/nginx/sites-available/elmistr-https
[[ "$ip" =~ ^[0-9a-fA-F.:]+$ ]] || { echo "Could not read your address"; exit 1; }
was=$(mktemp -d); cp -p "$site" "$was/site"; [ ! -f "$list" ] || cp -p "$list" "$was/list"
undo() { cp -p "$was/site" "$site"; if [ -f "$was/list" ]; then cp -p "$was/list" "$list"; else rm -f "$list"; fi; echo "Nothing was changed."; }

{ if [ "$mode" = add ] && [ -f "$list" ]; then grep -E '^allow ' "$list" | grep -vxF -e "allow $ip;" -e "allow all;" || true; fi
  echo "allow $ip;"; echo "deny all;"; } > "$was/new"
install -m 644 "$was/new" "$list"
# An older site file does not read the list yet.
if ! grep -qF "include $list;" "$site"; then
  sed -i -E "/^[[:space:]]*server_name[[:space:]]+[a-z0-9]/a\\    include $list;" "$site"
  [ "$(grep -cF "include $list;" "$site")" = 1 ] || { undo; echo "Could not find the place for the list in $site"; exit 1; }
fi
nginx -t -q || { undo; exit 1; }
systemctl reload nginx
echo "Only these can open the dev server now:"; grep '^allow ' "$list"
REMOTE
