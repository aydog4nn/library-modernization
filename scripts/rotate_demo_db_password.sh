#!/bin/sh
# Explicit local-demo password rotation. Existing named volumes are retained.
set -eu
# Accept the same Compose options as normal startup (e.g. --env-file and -p).
# Options are passed to Compose, never interpreted as shell code.
docker compose "$@" config --quiet
docker compose "$@" stop app
docker compose "$@" up -d --no-deps --force-recreate db
attempt=0
until docker compose "$@" exec -T db sh -c 'pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"' >/dev/null 2>&1; do
  attempt=$((attempt + 1))
  if [ "$attempt" -ge 60 ]; then
    echo 'Database did not become ready; existing volumes were retained.' >&2
    exit 1
  fi
  sleep 1
done
# The official image allows local socket administration inside the container.
# Read the new password from the recreated DB environment, not CLI arguments.
# psql quotes the value as a SQL literal, including quotes/backslashes safely.
docker compose "$@" exec -T db psql -X -v ON_ERROR_STOP=1 -U library_demo -d library_modernization <<'SQL'
\getenv desired_password POSTGRES_PASSWORD
ALTER ROLE library_demo PASSWORD :'desired_password';
SQL
docker compose "$@" up -d --no-deps --force-recreate --wait --wait-timeout 180 app
echo 'Demo database password updated; existing database and uploads retained.'
