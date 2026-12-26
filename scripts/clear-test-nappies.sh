#!/usr/bin/env bash
# Deletes the nappies that the two-phone test left in the live test family, and their photos with them. The test
# deletes its own, so this finds something only after a run that was stopped partway.
#
# It matters for the update test: versions before nappy photos close at every start in a family that has one.
#
#   SYNC_TEST_EMAIL_A=... SYNC_TEST_PASSWORD_A=... NESTBABY_SUPABASE_URL=... NESTBABY_SUPABASE_PUBLISHABLE_KEY=... \
#     scripts/clear-test-nappies.sh
#
# Only nappies with the test's own note go. Never prints the password or the sign-in it gets.
set -euo pipefail

for name in SYNC_TEST_EMAIL_A SYNC_TEST_PASSWORD_A NESTBABY_SUPABASE_URL NESTBABY_SUPABASE_PUBLISHABLE_KEY; do
  if [ -z "${!name:-}" ]; then echo "$name is not set" >&2; exit 2; fi
done

python3 - <<'PY'
import json
import os
import urllib.parse
import urllib.request

# The note of the nappy in TwoPhoneSyncTest.kt (NAPPY_PHOTO_NOTE).
NOTE = "Two-phone test: nappy photo"

url = os.environ["NESTBABY_SUPABASE_URL"].rstrip("/")
headers = {"apikey": os.environ["NESTBABY_SUPABASE_PUBLISHABLE_KEY"], "Content-Type": "application/json"}


def ask(method, path, query, body=None, **more):
    request = urllib.request.Request(
        f"{url}{path}?{urllib.parse.urlencode(query)}",
        method=method,
        headers={**headers, **more},
        data=None if body is None else json.dumps(body).encode(),
    )
    with urllib.request.urlopen(request, timeout=30) as answer:
        return json.load(answer)


account = {"email": os.environ["SYNC_TEST_EMAIL_A"], "password": os.environ["SYNC_TEST_PASSWORD_A"]}
session = ask("POST", "/auth/v1/token", {"grant_type": "password"}, account)
headers["Authorization"] = f"Bearer {session['access_token']}"

mine = {"type": "eq.nappy", "details->>note": f"eq.{NOTE}", "select": "id"}
gone = ask("DELETE", "/rest/v1/entry", mine, Prefer="return=representation")
print(f"Test nappies left by an earlier run and deleted now: {len(gone)}")

left = ask("GET", "/rest/v1/photo", {"entry_id": "not.is.null", "select": "id"})
if left:
    print(f"::warning::The test family has {len(left)} nappy photo(s) this test did not make: the update test will fail.")
PY
