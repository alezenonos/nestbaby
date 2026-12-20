#!/usr/bin/env bash
# Installs what backup.sh needs on a GitHub Ubuntu runner: the Postgres 17 client tools (the
# hosted backend's major version; the runner ships an older pg_dump, which refuses a newer server)
# and age for encryption. Adds the client tools to the job's PATH.
#
# age comes from its own release, pinned by checksum, because the distribution's age (1.1) cannot
# encrypt to the post-quantum keys (age1pq1...) that age-keygen -pq makes; those need 1.3 or newer.
set -euo pipefail
age_version="v1.3.1"
age_sha256="bdc69c09cbdd6cf8b1f333d372a1f58247b3a33146406333e30c0f26e8f51377"

sudo apt-get install -y -qq postgresql-common >/dev/null
sudo /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh -y >/dev/null
sudo apt-get install -y -qq postgresql-client-17 >/dev/null
echo "/usr/lib/postgresql/17/bin" >> "$GITHUB_PATH"

download="$(mktemp -d)"
curl -fsSL -o "$download/age.tar.gz" \
  "https://github.com/FiloSottile/age/releases/download/$age_version/age-$age_version-linux-amd64.tar.gz"
echo "$age_sha256  $download/age.tar.gz" | sha256sum --check --quiet
tar -xzf "$download/age.tar.gz" -C "$download"
sudo install -m 755 "$download/age/age" "$download/age/age-keygen" /usr/local/bin/
rm -rf "$download"
age --version
