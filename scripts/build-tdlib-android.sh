#!/usr/bin/env bash
# Build TDLib 1.8.72 libtdjni.so for TG Drive, matching core/telegram/TDLIB_PROVENANCE.md.
# Native libraries are ~30 MB each and are not committed to git.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="${OUT_DIR:-$ROOT/core/telegram/src/main/jniLibs}"
WORK_DIR="${WORK_DIR:-$ROOT/.tdlib-build}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
ANDROID_NDK_VERSION="${ANDROID_NDK_VERSION:-28.2.13676358}"
CMAKE_VERSION="${CMAKE_VERSION:-3.31.6}"
TDLIB_COMMIT="ba53e6aefe05047ca11c476bfad519c5d580e7d5"
OPENSSL_COMMIT="938b2b47eb2a7c2d12fd0f23aa14b560249883ca"
ANDROID_API_LEVEL=26
ANDROID_STL="c++_static"
ABIS=(arm64-v8a armeabi-v7a x86_64)
JOBS="${JOBS:-$(nproc)}"

if [[ -z "$ANDROID_SDK_ROOT" || ! -d "$ANDROID_SDK_ROOT" ]]; then
  echo "Set ANDROID_HOME or ANDROID_SDK_ROOT to an Android SDK that includes NDK $ANDROID_NDK_VERSION." >&2
  exit 1
fi

NDK_ROOT="$ANDROID_SDK_ROOT/ndk/$ANDROID_NDK_VERSION"
CMAKE_BIN="$ANDROID_SDK_ROOT/cmake/$CMAKE_VERSION/bin"
if [[ ! -d "$NDK_ROOT" ]]; then
  echo "Android NDK $ANDROID_NDK_VERSION not found at $NDK_ROOT" >&2
  exit 1
fi
if [[ ! -x "$CMAKE_BIN/cmake" ]]; then
  echo "CMake $CMAKE_VERSION not found at $CMAKE_BIN" >&2
  exit 1
fi

for tool in git cmake ninja gperf make perl php python3; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "Missing required tool: $tool" >&2
    exit 1
  fi
done

export PATH="$CMAKE_BIN:$PATH"
mkdir -p "$WORK_DIR" "$OUT_DIR"

if [[ ! -d "$WORK_DIR/td/.git" ]]; then
  git clone https://github.com/tdlib/td.git "$WORK_DIR/td"
fi
git -C "$WORK_DIR/td" fetch --depth 1 origin "$TDLIB_COMMIT"
git -C "$WORK_DIR/td" checkout --detach "$TDLIB_COMMIT"

if [[ ! -d "$WORK_DIR/openssl/.git" ]]; then
  git clone https://github.com/openssl/openssl.git "$WORK_DIR/openssl"
fi
git -C "$WORK_DIR/openssl" fetch --depth 1 origin "$OPENSSL_COMMIT"
git -C "$WORK_DIR/openssl" checkout --detach "$OPENSSL_COMMIT"

HOST_ARCH="linux-x86_64"
TOOLCHAIN="$NDK_ROOT/toolchains/llvm/prebuilt/$HOST_ARCH"
export ANDROID_NDK_ROOT="$NDK_ROOT"
export ANDROID_NDK_HOME="$NDK_ROOT"
export PATH="$TOOLCHAIN/bin:$PATH"

OPENSSL_INSTALL="$WORK_DIR/openssl-android"

build_openssl_abi() {
  local abi="$1"
  local target api
  case "$abi" in
    arm64-v8a) target=android-arm64; api=26 ;;
    armeabi-v7a) target=android-arm; api=26 ;;
    x86_64) target=android-x86_64; api=26 ;;
    *) echo "Unsupported ABI $abi" >&2; exit 1 ;;
  esac
  echo "Building OpenSSL for $abi..."
  local src="$WORK_DIR/openssl-src-$abi"
  rm -rf "$src"
  cp -a "$WORK_DIR/openssl" "$src"
  pushd "$src" >/dev/null
  local ldflags=""
  if [[ "$abi" == "arm64-v8a" || "$abi" == "x86_64" ]]; then
    ldflags="-Wl,-z,max-page-size=16384"
  fi
  LDFLAGS="$ldflags" ./Configure "$target" no-shared no-tests -U__ANDROID_API__ -D__ANDROID_API__="$api"
  make -j"$JOBS"
  mkdir -p "$OPENSSL_INSTALL/$abi/lib"
  cp libcrypto.a libssl.a "$OPENSSL_INSTALL/$abi/lib/"
  cp -r include "$OPENSSL_INSTALL/$abi/"
  popd >/dev/null
}

for abi in "${ABIS[@]}"; do
  if [[ -f "$OPENSSL_INSTALL/$abi/lib/libcrypto.a" && -f "$OPENSSL_INSTALL/$abi/lib/libssl.a" ]]; then
    echo "Reusing OpenSSL for $abi"
  else
    build_openssl_abi "$abi"
  fi
done

EXAMPLE="$WORK_DIR/td/example/android"
echo "Generating TDLib sources..."
rm -rf "$WORK_DIR/tdlib-native"
mkdir -p "$WORK_DIR/tdlib-native"
cmake -S "$EXAMPLE" -B "$WORK_DIR/tdlib-native" -DTD_GENERATE_SOURCE_FILES=ON
cmake --build "$WORK_DIR/tdlib-native" -j"$JOBS"

for abi in "${ABIS[@]}"; do
  echo "Building TDLib for $abi..."
  local_build="$WORK_DIR/tdlib-$abi"
  rm -rf "$local_build"
  cmake -S "$EXAMPLE" -B "$local_build" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK_ROOT/build/cmake/android.toolchain.cmake" \
    -DOPENSSL_ROOT_DIR="$OPENSSL_INSTALL/$abi" \
    -DCMAKE_BUILD_TYPE=MinSizeRel \
    -GNinja \
    -DANDROID_ABI="$abi" \
    -DANDROID_STL="$ANDROID_STL" \
    -DANDROID_PLATFORM="android-$ANDROID_API_LEVEL"
  cmake --build "$local_build" --target tdjni -j"$JOBS"
  mkdir -p "$OUT_DIR/$abi"
  "$TOOLCHAIN/bin/llvm-strip" --strip-unneeded "$local_build/libtdjni.so" -o "$OUT_DIR/$abi/libtdjni.so"
  echo "Wrote $OUT_DIR/$abi/libtdjni.so"
  sha256sum "$OUT_DIR/$abi/libtdjni.so"
done

echo "TDLib native libraries are in $OUT_DIR"
echo "Compare SHA-256 values with core/telegram/TDLIB_PROVENANCE.md."
