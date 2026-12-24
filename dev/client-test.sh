#!/usr/bin/env bash
# Runs the server and client tests side by side, with no window, and stops at once if the game can't start.
# Screenshots land in build/run/clientGameTest/screenshots.
set -uo pipefail
cd "$(dirname "$0")/.."
log="${1:-build/client-test.log}"
mkdir -p "$(dirname "$log")"
export GIBS_NAME="gibs-gradle-test-$$" GIBS_WRAP="xvfb-run -a"
trap 'docker stop -t 3 "$GIBS_NAME" >/dev/null 2>&1' EXIT
timeout "${GIBS_TIMEOUT:-240}" dev/gradle.sh runGameTest runClientGameTest --continue >"$log" 2>&1 &
run=$!
while kill -0 "$run" 2>/dev/null; do
  if grep -qE 'Failed to create backend OpenGL|Caught error loading resourcepacks|Preparing crash report|Mixin apply .* failed' "$log"; then
    sleep 3
    echo "The game failed to start or crashed. See $log"
    exit 1
  fi
  sleep 1
done
wait "$run"
