#!/usr/bin/env bash
set -euo pipefail
umask 077

: "${VPS_HOST:?Set VPS_HOST}"
: "${VPS_USER:?Set the GitHub Actions variable VPS_USER}"
: "${VPS_SSH_KEY:?Set the GitHub Actions secret VPS_SSH_KEY}"
: "${GITHUB_SHA:?Set GITHUB_SHA}"
[[ "$VPS_HOST" =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]*$ ]]
[[ "$VPS_USER" =~ ^[a-z_][a-z0-9_-]*$ ]]
[[ "$GITHUB_SHA" =~ ^[0-9a-f]{40}$ ]]

temporary=$(mktemp -d)
trap 'rm -rf -- "$temporary"' EXIT
printf '%s\n' "$VPS_SSH_KEY" > "$temporary/key"
unset VPS_SSH_KEY

ssh-keyscan -T 10 -t ed25519 "$VPS_HOST" > "$temporary/known_hosts"
fingerprint=$(ssh-keygen -lf "$temporary/known_hosts" | awk '{print $2}')
if [[ "$fingerprint" != 'SHA256:oTxgYFNaKnhatksK7BCF6Bh6xR+Ta9BWZlUw0B5WH6k' ]]; then
    echo 'Unexpected SSH host key for the lab VPS.' >&2
    exit 1
fi

options=(-i "$temporary/key" -o IdentitiesOnly=yes -o BatchMode=yes -o StrictHostKeyChecking=yes
    -o "UserKnownHostsFile=$temporary/known_hosts" -o GlobalKnownHostsFile=/dev/null
    -o ConnectTimeout=10 -o ServerAliveInterval=15 -o ServerAliveCountMax=3)
target="$VPS_USER@$VPS_HOST"
release=".local/share/bridge-protocol-lab/releases/$GITHUB_SHA"

ssh "${options[@]}" "$target" "umask 077; mkdir -p \"\$HOME/$release\""
scp "${options[@]}" docker-compose.yml deploy/docker-compose.vps.yml "$target:$release/"

docker image save "bridge-protocol-lab-app:$GITHUB_SHA" "bridge-protocol-lab-minimax:$GITHUB_SHA" |
    gzip | ssh "${options[@]}" "$target" docker image load

ssh "${options[@]}" "$target" "bash -s -- '$GITHUB_SHA'" <<'REMOTE'
set -euo pipefail
umask 077

export LAB_IMAGE_TAG="$1"
directory="$HOME/.local/share/bridge-protocol-lab"
release="$directory/releases/$LAB_IMAGE_TAG"

if [[ ! -s "$directory/.env" ]]; then
    postgres_password=$(openssl rand -hex 24)
    minimax_password=$(openssl rand -hex 24)
    temporary_env=$(mktemp "$directory/.env.XXXXXX")
    printf 'POSTGRES_PASSWORD=%s\nMINIMAX_DB_PASSWORD=%s\n' "$postgres_password" "$minimax_password" > "$temporary_env"
    mv -- "$temporary_env" "$directory/.env"
fi

docker compose --project-name bridge-protocol-lab --env-file "$directory/.env" \
    -f "$release/docker-compose.yml" -f "$release/docker-compose.vps.yml" \
    up --detach --no-build --wait --wait-timeout 180
REMOTE

curl --noproxy '*' --fail --silent --show-error --connect-timeout 5 --max-time 10 \
    --retry 12 --retry-delay 3 --retry-max-time 60 --retry-connrefused \
    --output /dev/null "http://$VPS_HOST:8080/api/boards"
