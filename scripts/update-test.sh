#!/usr/bin/env bash
# Checks that updating from an earlier version keeps the phone's data: entries, a memory's photo, and
# changes made offline that were not sent yet, a new entry and a correction (app/src/androidTest/.../update/UpdateKeepsDataTest.kt).
#
#   PREVIOUS=<commit or tag> SYNC_TEST_EMAIL_A=... SYNC_TEST_PASSWORD_A=... \
#     NESTBABY_SUPABASE_URL=... NESTBABY_SUPABASE_PUBLISHABLE_KEY=... NESTBABY_POWERSYNC_URL=... \
#     scripts/update-test.sh results/update
#
# 1. Builds the previous version, with this version's copy of the test added, and this version.
# 2. Starts one emulator, installs the previous version and puts data into it, leaving the phone offline.
# 3. Installs this version over it, as an update does, and checks the data is all there.
#
# Both builds are debug builds signed by this machine's debug key, so the second installs over the first.
# Writes a JUnit-style results.xml into the folder given. Never prints the test account's password.
set -euo pipefail

out="${1:?usage: scripts/update-test.sh <results folder>}"
: "${PREVIOUS:?PREVIOUS (the version to update from) is not set}"
for name in SYNC_TEST_EMAIL_A SYNC_TEST_PASSWORD_A NESTBABY_SUPABASE_URL NESTBABY_SUPABASE_PUBLISHABLE_KEY \
  NESTBABY_POWERSYNC_URL; do
  if [ -z "${!name:-}" ]; then echo "$name is not set" >&2; exit 2; fi
done
: "${ANDROID_HOME:?ANDROID_HOME is not set}"

repo="$(git rev-parse --show-toplevel)"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
work="$(mktemp -d)"
previous="$work/previous"
test_file="app/src/androidTest/kotlin/com/alezenonos/nestbaby/update/UpdateKeepsDataTest.kt"
apk="app/build/outputs/apk/debug/app-debug.apk"
test_apk="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
run_id="$(cat /proc/sys/kernel/random/uuid)"
seed_result=failed
check_result=failed

finish() {
  {
    echo '<?xml version="1.0" encoding="UTF-8"?>'
    echo '<testsuite name="update">'
    for pair in "seedBeforeTheUpdate:$seed_result" "C4_anUpdateKeepsEntriesPhotosAndUnsentChanges:$check_result"; do
      echo "  <testcase classname=\"com.alezenonos.nestbaby.update.UpdateKeepsDataTest\" name=\"${pair%%:*}\">"
      [ "${pair##*:}" = passed ] || echo '    <failure message="failed"/>'
      echo '  </testcase>'
    done
    echo '</testsuite>'
  } > "$out/results.xml"
  adb emu kill >/dev/null 2>&1 || true
  git -C "$repo" worktree remove --force "$previous" >/dev/null 2>&1 || true
  # The emulator may still be writing here as it stops. A folder left behind is not a failed check, and
  # without this it would turn one that passed into a failure.
  rm -rf "$work" || true
}
trap finish EXIT

echo "== Building the previous version ($PREVIOUS) and this one"
git -C "$repo" worktree add --detach "$previous" "$PREVIOUS" >/dev/null
mkdir -p "$previous/$(dirname "$test_file")"
cp "$repo/$test_file" "$previous/$test_file"
(cd "$previous" && ./gradlew --no-daemon -q :app:assembleDebug :app:assembleDebugAndroidTest)
(cd "$repo" && ./gradlew --no-daemon -q :app:assembleDebug :app:assembleDebugAndroidTest)

echo "== Starting the emulator"
image="system-images;android-36;google_apis;x86_64"
# yes stops with a broken pipe once sdkmanager is done; that is not a failure.
{ yes 2>/dev/null || true; } | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install "$image" emulator platform-tools >/dev/null
# One folder for both tools: on the runner they otherwise look in different places.
export ANDROID_AVD_HOME="$work/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd --force -n update-test -k "$image" -d pixel_6 >/dev/null
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
emulator -avd update-test -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics \
  -gpu swiftshader_indirect >"$work/emulator.log" 2>&1 &
# Gives up after 5 minutes, showing the emulator's own output, rather than waiting for ever.
booted=no
for _ in $(seq 1 150); do
  if [ "$(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then booted=yes; break; fi
  sleep 2
done
if [ "$booted" != yes ]; then
  echo "the emulator did not start; its output:" >&2
  tail -n 40 "$work/emulator.log" >&2
  exit 1
fi

# Runs one half of the test; true when it passed. Shows the runner's output with the password masked.
run_half() {
  local output
  output="$(timeout 600 adb shell am instrument -w \
    -e class "com.alezenonos.nestbaby.update.UpdateKeepsDataTest#$1" \
    -e updateRunId "$run_id" \
    -e syncTestEmailA "$SYNC_TEST_EMAIL_A" \
    -e syncTestPasswordA "$SYNC_TEST_PASSWORD_A" \
    com.alezenonos.nestbaby.test/androidx.test.runner.AndroidJUnitRunner 2>&1 || true)"
  printf '%s\n' "${output//"$SYNC_TEST_PASSWORD_A"/***}" | tail -n 40
  grep -q '^OK (1 test)' <<<"$output"
}

echo "== Deleting what a stopped two-phone test left in the test family"
"$repo/scripts/clear-test-nappies.sh"

echo "== The previous version: putting data in"
adb install "$previous/$apk" >/dev/null
adb install "$previous/$test_apk" >/dev/null
run_half seedBeforeTheUpdate && seed_result=passed
[ "$seed_result" = passed ] || { echo "putting data into the previous version failed" >&2; exit 1; }

echo "== This version, installed over it: checking the data"
adb install -r "$repo/$apk" >/dev/null
adb install -r "$repo/$test_apk" >/dev/null
run_half C4_anUpdateKeepsEntriesPhotosAndUnsentChanges && check_result=passed
[ "$check_result" = passed ] || { echo "the update lost data" >&2; exit 1; }
echo "The update kept everything."
