#!/bin/sh
# One-shot build:
#   Clean-Room Lazy JIT APK (no PC game copy needed at build time):
#     tools/build.sh --lazy               -> out/NoImNotAHuman-Android-Lazy-<version>.apk
#   Expert AOT APK (static recompilation from your own PC copy):
#     tools/build.sh "/path/to/No, I'm not a Human" -> out/NoImNotAHuman-Android-AOT-<version>.apk
#
# Run inside the build image (docker/Dockerfile), or on a Linux host with Rust + aarch64-linux-android,
# clang, python3, and ANDROID_SDK pointing at an SDK with NDK 27.3.13750724 and CMake 3.31.6.
# Optional signing env vars: NINAH_KEYSTORE, NINAH_KEYSTORE_PASSWORD, NINAH_KEY_ALIAS, NINAH_KEY_PASSWORD
# (otherwise a persistent release keystore in work/release.keystore is generated and reused).
set -e
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"

LAZY=0
if [ "$1" = "--lazy" ]; then
  LAZY=1
else
  IN=${1:?usage: tools/build.sh --lazy | </path/to/No, I\'m not a Human>}
  [ -f "$IN/NoImNotAHuman.exe" ] || { echo "NoImNotAHuman.exe not found in: $IN"; exit 1; }
  [ -f "$IN/UnityPlayer.dll" ] || { echo "UnityPlayer.dll not found in: $IN"; exit 1; }
  [ -f "$IN/GameAssembly.dll" ] || { echo "GameAssembly.dll not found in: $IN"; exit 1; }

  check_hash() {
    local rel="$1" want="$2"
    local have=$(sha256sum "$IN/$rel" | cut -d' ' -f1)
    if [ "$have" != "$want" ]; then
      echo "$rel SHA-256: $have"
      echo "Expected:          $want"
      [ -n "$FORCE" ] || { echo "Other builds will most likely not work; set FORCE=1 to try anyway."; exit 1; }
    fi
  }
  check_hash "NoImNotAHuman.exe"                                      0f29ca61f2667c5a6e3f73ea6ba4672aacffa90caded20a2aa86ad9fa191d8e0
  check_hash "UnityPlayer.dll"                                        3e68df9de5798e52a72d1869d3449b6d4d5f0c6cb017d40c8c110ef2d599f7f1
  check_hash "GameAssembly.dll"                                       de2c120d90e757916d74c298f264040df0cda1ddaa8c412e438aeee72eb4dc3f
  check_hash "baselib.dll"                                            95b5b5659d01d4c22a474ee41d3acc04b440ae230880dc3d4e04c7f8662e5429
  check_hash "NoImNotAHuman_Data/Plugins/x86_64/lib_burst_generated.dll" 8db33e93eefcfd1abd39ecea3dc709d50a279b7daf8fb8d12fca75ff70a50aac
fi

SDK=${ANDROID_SDK:-/sdk}
[ -d "$SDK/ndk/27.3.13750724" ] || { echo "ANDROID_SDK ($SDK) has no ndk/27.3.13750724"; exit 1; }

echo "== 1/6 third-party sources"
sh tools/fetch_deps.sh

if [ "$LAZY" = "1" ]; then
  echo "== 2/6 build clean-room Cranelift ARM64 JIT (libninahjit.a)"
  if [ ! -f jit/target/aarch64-linux-android/release/libninahjit.a ] || [ -n "$FORCE" ]; then
    (cd jit && cargo build --release --target aarch64-linux-android)
  fi
  echo "== 3/6 skipped (clean-room Lazy JIT compiles guest functions on-device)"
else
  echo "== 2/6 rebase & stage the 5 Win64 PE modules"
  mkdir -p ref/lift work/stage work/cat gen
  cp "$IN/NoImNotAHuman.exe" work/stage/NoImNotAHuman.exe
  cp "$IN/UnityPlayer.dll" work/stage/UnityPlayer.dll
  cp "$IN/GameAssembly.dll" work/stage/GameAssembly.dll
  cp "$IN/baselib.dll" work/stage/baselib.dll
  cp "$IN/NoImNotAHuman_Data/Plugins/x86_64/lib_burst_generated.dll" work/stage/lib_burst_generated.dll
  python3 tools/rebase.py work/stage ref/lift \
    NoImNotAHuman.exe=0x140000000 \
    UnityPlayer.dll=0x180000000 \
    GameAssembly.dll=0x182400000 \
    baselib.dll=0x187500000 \
    lib_burst_generated.dll=0x187600000

  echo "== 3/6 function catalogs & x86-64 -> C lift (several minutes)"
  for M in NoImNotAHuman UnityPlayer GameAssembly baselib lib_burst_generated; do
    PE="ref/lift/$M.dll"; [ -f "$PE" ] || PE="ref/lift/$M.exe"
    python3 tools/pdata_catalog.py "$PE" "work/cat/$M.txt"
    sh tools/lift_module.sh "$M"
  done
fi

echo "== 4/6 prepare DXVK Native D3D11 & compile built-in Vulkan shaders"
SRC=build/dxvk-src
if [ ! -f "$SRC/PREPARE_SHA256" ] || [ "$(cat "$SRC/PREPARE_SHA256")" != "$(sha256sum gfx/dxvk/prepare.py | cut -d' ' -f1)" ]; then
  git config --global --add safe.directory '*' 2>/dev/null || true
  python3 gfx/dxvk/prepare.py third_party/dxvk-native "$SRC"
  python3 gfx/dxvk/shaders.py "$SRC"
fi

echo "== 5/6 compile native Android libraries (arm64-v8a)"
W64_LAZY_JIT=$LAZY sh tools/build_android_so.sh

echo "== 6/6 build & sign APK"
if [ -z "$NINAH_KEYSTORE" ]; then
  KS="$ROOT/work/release.keystore"
  if [ ! -f "$KS" ]; then
    keytool -genkeypair -v -keystore "$KS" -storepass android -keypass android \
      -alias ninah -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=NoImNotAHumanAndroid, O=LocalBuild" >/dev/null 2>&1
  fi
  export NINAH_KEYSTORE="$KS" NINAH_KEYSTORE_PASSWORD=android NINAH_KEY_ALIAS=ninah NINAH_KEY_PASSWORD=android
fi
export NINAH_LAZY_JIT=$LAZY
echo "sdk.dir=$SDK" > android/local.properties
(cd android && sh ./gradlew -q --no-daemon assembleRelease)
VER=$(grep -o 'versionName = "[^"]*"' android/app/build.gradle.kts | cut -d'"' -f2)
mkdir -p out
if [ "$LAZY" = "1" ]; then
  OUT="out/NoImNotAHuman-Android-Lazy-$VER.apk"
else
  OUT="out/NoImNotAHuman-Android-AOT-$VER.apk"
fi
cp android/app/build/outputs/apk/release/app-release.apk "$OUT"
BT=$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -n 1 || true)
if [ -n "$BT" ] && [ -x "$BT/zipalign" ] && [ -x "$BT/apksigner" ]; then
  "$BT/zipalign" -P 16 -f 4 "$OUT" "$OUT.aligned"
  "$BT/apksigner" sign --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
    --ks "$NINAH_KEYSTORE" --ks-pass "pass:$NINAH_KEYSTORE_PASSWORD" \
    --ks-key-alias "$NINAH_KEY_ALIAS" --key-pass "pass:$NINAH_KEY_PASSWORD" \
    --out "$OUT" "$OUT.aligned"
  rm -f "$OUT.aligned" "$OUT.idsig"
  "$BT/zipalign" -c -P 16 4 "$OUT"
  "$BT/apksigner" verify --verbose "$OUT" | head -n 10
fi
ls -lh "$OUT"
sha256sum "$OUT"
echo "done. Install with: adb install -r $OUT"
