#!/bin/sh
# Build Android APK in Docker:
#   Clean-Room Lazy JIT APK (no PC copy required at build time):
#     ./build.sh --lazy
#   Expert AOT APK (static recompilation from your own PC copy):
#     ./build.sh "/path/to/No, I'm not a Human"
# Optional env: JOBS=8, FORCE=1, IMAGE=ninah-build,
#               NINAH_KEYSTORE, NINAH_KEYSTORE_PASSWORD, NINAH_KEY_ALIAS, NINAH_KEY_PASSWORD
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)
IN=${1:?usage: ./build.sh --lazy | </path/to/No, I\'m not a Human>}
IMAGE=${IMAGE:-ninah-build}

if ! docker image inspect "$IMAGE" >/dev/null 2>&1; then
  echo "== building Docker image $IMAGE (first run only)"
  docker build -t "$IMAGE" "$ROOT/docker"
fi

if [ "$IN" = "--lazy" ]; then
  exec docker run --rm \
    -v "$ROOT":/w \
    -w /w \
    -e JOBS="${JOBS:-$(nproc 2>/dev/null || echo 8)}" \
    -e FORCE="${FORCE:-}" \
    -e NINAH_KEYSTORE="${NINAH_KEYSTORE:-}" \
    -e NINAH_KEYSTORE_PASSWORD="${NINAH_KEYSTORE_PASSWORD:-}" \
    -e NINAH_KEY_ALIAS="${NINAH_KEY_ALIAS:-}" \
    -e NINAH_KEY_PASSWORD="${NINAH_KEY_PASSWORD:-}" \
    "$IMAGE" sh tools/build.sh --lazy
fi

MOUNT=$(cd "$IN" && pwd)

exec docker run --rm \
  -v "$ROOT":/w \
  -v "$MOUNT":/game:ro \
  -w /w \
  -e JOBS="${JOBS:-$(nproc 2>/dev/null || echo 8)}" \
  -e FORCE="${FORCE:-}" \
  -e NINAH_KEYSTORE="${NINAH_KEYSTORE:-}" \
  -e NINAH_KEYSTORE_PASSWORD="${NINAH_KEYSTORE_PASSWORD:-}" \
  -e NINAH_KEY_ALIAS="${NINAH_KEY_ALIAS:-}" \
  -e NINAH_KEY_PASSWORD="${NINAH_KEY_PASSWORD:-}" \
  "$IMAGE" sh tools/build.sh /game
