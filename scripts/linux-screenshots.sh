#!/usr/bin/env bash
# Runs the screenshot tests in Linux, as CI's x86 runner does, so a Mac gets CI's result.
#
# Usage: scripts/linux-screenshots.sh [check|record]
#   check (default): compare the screens with the committed references.
#   record: draw the references again and copy them into this checkout, to commit.
# Needs Docker running. The first run builds the image and fills a Gradle cache volume, which
# takes a while (about 20 minutes on an Apple-silicon Mac, which emulates x86); later runs are quicker.
# The tests run on a copy of this checkout's files, committed or not, so the Mac's build folder is
# left alone.
set -euo pipefail

cd "$(dirname "$0")/.."

mode="${1:-check}"
case "$mode" in
  check) task=":app:testDebugScreenshotTestDefaultTestSuite" ;;
  record) task=":app:updateDebugScreenshotTestDefaultTestSuite" ;;
  *) echo "Usage: $0 [check|record]" >&2; exit 2 ;;
esac

image="nestbaby-linux-screenshots:1"
references="app/src/screenshotTestDefaultDebug/reference"
# Under the home folder: Docker Desktop shares it, not the system temp folder.
work_root="$HOME/.cache/nestbaby-linux-screenshots"

if ! docker image inspect "$image" >/dev/null 2>&1; then
  docker build --platform linux/amd64 -t "$image" scripts/linux-screenshots
fi

# A folder of its own for each run, so runs from two worktrees at once cannot mix their files.
mkdir -p "$work_root"
copy="$(mktemp -d "$work_root/work.XXXXXX")"
trap 'rm -rf "${copy:?}"' EXIT
# Tracked and new files, without what .gitignore leaves out (build folders, local.properties).
# A tracked file deleted here is left out.
git ls-files -z --cached --others --exclude-standard |
  while IFS= read -r -d '' file; do
    if [ -e "$file" ]; then printf '%s\0' "$file"; fi
  done |
  xargs -0 tar -cf - | tar -xf - -C "$copy"

docker run --rm --platform linux/amd64 \
  -v nestbaby-linux-gradle:/root/.gradle -v "$copy":/work -w /work \
  "$image" ./gradlew --no-daemon --console=plain "$task"

if [ "$mode" = record ]; then
  cp -R "$copy/$references/." "$references/"
  git status --short -- "$references"
fi
