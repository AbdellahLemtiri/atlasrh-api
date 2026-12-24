#!/bin/sh
set -eu
cd "$(dirname "$0")"
env_file="${XDG_CONFIG_HOME:-$HOME/.config}/atlasrh/sonar.env"
if [ ! -f "$env_file" ]; then
    umask 077
    mkdir -p "$(dirname "$env_file")"
    password=$(openssl rand -hex 32)
    (set -C; printf 'SONAR_DB_PASSWORD=%s\n' "$password" > "$env_file")
    unset password
fi
exec docker compose --env-file "$env_file" -f compose.yaml -f compose.postgres.yaml --profile analysis "$@"
