#!/usr/bin/env bash
# Runs every check locally, one suite at a time, prints a results table and posts it on the
# branch's pull request as a single comment that each run updates in place.
#
# Usage: scripts/local-ci.sh [--no-post] [PR_NUMBER]
#   Without PR_NUMBER it finds the open pull request for the current branch.
#   --no-post prints the table only.
# Needs: ANDROID_HOME, and the GitHub CLI (`gh`) signed in for posting.
# Exits non-zero if any suite failed. A skipped suite is not a pass: the table says why it was
# skipped, and GitHub's CI or a hand-started workflow has to cover it.
set -uo pipefail

cd "$(dirname "$0")/.."

post=true
pr=""
for arg in "$@"; do
  case "$arg" in
    --no-post) post=false ;;
    *) pr="$arg" ;;
  esac
done

marker="<!-- nestbaby-local-ci -->"
log_dir="build/local-ci"
mkdir -p "$log_dir"
rows=()
failed=0

# run NAME COMMAND...: runs one suite and records its result.
run() {
  local name="$1"
  shift
  local log="$log_dir/$(echo "$name" | tr -cs 'A-Za-z0-9' '-' | tr 'A-Z' 'a-z').log"
  local start=$SECONDS
  echo "== $name: $*"
  if "$@" >"$log" 2>&1; then
    rows+=("| $name | 🟢 Passed | $((SECONDS - start)) s | \`$*\` |")
  else
    rows+=("| $name | 🔴 Failed (log: \`$log\`) | $((SECONDS - start)) s | \`$*\` |")
    failed=1
    tail -n 20 "$log"
  fi
}

# skip NAME REASON COMMAND: records a suite that could not run here.
skip() {
  rows+=("| $1 | 🟠 Skipped: $2 | | \`$3\` |")
  echo "== $1: skipped ($2)"
}

run "Kotlin style (ktlint)" ./gradlew --console=plain :app:ktlintCheck
run "Code smells (detekt)" ./gradlew --console=plain :app:detektMain :app:detektTest
run "Android Lint" ./gradlew --console=plain :app:lintDebug
run "Unit tests" ./gradlew --console=plain :app:testDebugUnitTest
run "Line coverage (Kover, 80%)" ./gradlew --console=plain :app:koverVerifyDebug
run "Mutation testing (PIT, 90%)" ./gradlew --console=plain :app:pitestDebug
# The references are drawn on Linux, as CI's runner draws them; a Mac draws text slightly differently.
if [ "$(uname)" = "Linux" ]; then
  run "Screenshot tests" ./gradlew --console=plain :app:testDebugScreenshotTestDefaultTestSuite
elif docker info >/dev/null 2>&1; then
  run "Screenshot tests (in Linux)" scripts/linux-screenshots.sh check
else
  skip "Screenshot tests" "the references are drawn on Linux and Docker is not running" \
    "scripts/linux-screenshots.sh check"
fi
run "Debug build" ./gradlew --console=plain :app:assembleDebug

if pg_isready --quiet 2>/dev/null; then
  run "Backend schema tests" supabase/tests/run.sh
  if command -v age >/dev/null; then
    run "Backup script tests" supabase/backup/test.sh
  else
    skip "Backup script tests" "age is not installed" "supabase/backup/test.sh"
  fi
  run "Photo check tests" supabase/backup/check-photos.test.sh
else
  skip "Backend schema tests" "no Postgres server reachable" "supabase/tests/run.sh"
  skip "Backup script tests" "no Postgres server reachable" "supabase/backup/test.sh"
  skip "Photo check tests" "no Postgres server reachable" "supabase/backup/check-photos.test.sh"
fi
if command -v node >/dev/null; then
  run "Photo clean-up tests" node --test supabase/functions/clear-photos/clear.test.mjs
else
  skip "Photo clean-up tests" "Node is not installed" "node --test supabase/functions/clear-photos/clear.test.mjs"
fi

if [ -w /dev/kvm ] || [ "$(uname)" = "Darwin" ]; then
  # Blank backend settings, as on CI: with a developer's own settings the app opens on sign-in, not the
  # sample data the tests use, and the tests would write to the real backend.
  run "Emulator tests" ./gradlew --console=plain :app:pixel6Api36DebugAndroidTest \
    -Pnestbaby.supabaseUrl= -Pnestbaby.supabasePublishableKey= -Pnestbaby.powersyncUrl=
else
  skip "Emulator tests" "no hardware virtualisation (KVM)" "./gradlew :app:pixel6Api36DebugAndroidTest"
fi

skip "Two-phone sync (live services)" "uses the live services; GitHub runs it on main" \
  "the sync-e2e job in .github/workflows/ci.yml"

sha="$(git rev-parse HEAD)"
dirty=""
if [ -n "$(git status --porcelain)" ]; then
  dirty=" **plus uncommitted or untracked changes**, so these results may not match the pushed commit"
fi
if [ "$failed" = 0 ]; then summary="🟢 No suite failed"; else summary="🔴 At least one suite failed"; fi

body="$marker
### Local checks: $summary

Run on a developer machine, **not GitHub CI**, at commit \`$sha\`$dirty, $(date -u '+%Y-%m-%d %H:%M UTC').

| Suite | Result | Time | Command |
|---|---|---|---|
$(printf '%s\n' "${rows[@]}")

🟠 Skipped means not checked here: missing evidence is not a pass."

echo
echo "$body"

if [ "$post" = true ]; then
  if [ -z "$pr" ]; then
    branch="$(git rev-parse --abbrev-ref HEAD)"
    owner="$(gh api 'repos/{owner}/{repo}' -q .owner.login)"
    pr="$(gh api "repos/{owner}/{repo}/pulls?state=open&head=$owner:$branch" -q '.[0].number')"
  fi
  if [ -z "$pr" ] || [ "$pr" = "null" ]; then
    echo "No open pull request for this branch: not posted." >&2
  else
    # Look through every page of comments, so a long PR still gets its one comment updated.
    comment=""
    read_ok=true
    page=1
    while [ -z "$comment" ]; do
      found="$(gh api "repos/{owner}/{repo}/issues/$pr/comments?per_page=100&page=$page" \
        -q "(length | tostring) + \" \" + ([.[] | select(.body | startswith(\"$marker\"))][0].id | tostring)")" \
        || { echo "Could not read the pull request's comments: not posted." >&2; read_ok=false; failed=1; break; }
      count="${found%% *}"
      id="${found#* }"
      [ "$id" != "null" ] && comment="$id"
      [ "$count" -lt 100 ] && break
      page=$((page + 1))
    done
    if [ -n "$comment" ]; then
      gh api -X PATCH "repos/{owner}/{repo}/issues/comments/$comment" -f body="$body" -q .html_url \
        || { echo "Could not update the results comment." >&2; failed=1; }
    elif [ "$read_ok" = true ]; then
      gh api "repos/{owner}/{repo}/issues/$pr/comments" -f body="$body" -q .html_url \
        || { echo "Could not post the results comment." >&2; failed=1; }
    fi
  fi
fi

exit "$failed"
