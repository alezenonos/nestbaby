#!/usr/bin/env bash
# Installs what backup.sh needs on a GitHub Ubuntu runner: the Postgres 17 client tools (the
# hosted backend's major version; the runner ships an older pg_dump, which refuses a newer server)
# and age for encryption. Adds the client tools to the job's PATH.
set -euo pipefail
sudo apt-get install -y -qq postgresql-common >/dev/null
sudo /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh -y >/dev/null
sudo apt-get install -y -qq postgresql-client-17 age >/dev/null
echo "/usr/lib/postgresql/17/bin" >> "$GITHUB_PATH"
