#!/usr/bin/env bash
# Runs Gradle inside the throwaway build container: dev/gradle.sh build
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
cache="${XDG_CACHE_HOME:-$HOME/.cache}/gibs-and-gunpowder-gradle"
mkdir -p "$cache"
exec docker run --rm --init --name "${GIBS_NAME:-gibs-gradle-$$}" \
  --user "$(id -u):$(id -g)" --security-opt label=disable --security-opt no-new-privileges --cap-drop ALL \
  --memory 10g --cpus 8 -e HOME=/tmp -e GIBS_ONLY="${GIBS_ONLY:-}" -e JAVA_TOOL_OPTIONS=-Drenderpearl.vulkan.allowcpudevice=true -e GRADLE_USER_HOME=/gradle \
  -v "$cache:/gradle" -v "$here:/work" -w /work \
  "${GIBS_IMAGE:-gibs-and-gunpowder-build}" ${GIBS_WRAP:-} ./gradlew --no-daemon --console=plain "$@"
