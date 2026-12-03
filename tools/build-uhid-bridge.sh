#!/data/user/0/ai.antigem/files/usr/bin/bash
# Builds the arm64 JNI bridge on this aarch64 phone.
# The installed NDK only ships linux-x86_64 host binaries, so Gradle's
# externalNativeBuild cannot run here. Termux clang is aarch64 and uses the
# NDK sysroot for Android headers and libs.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
NDK="${NDK:-$SDK/ndk/27.2.12479018}"
SYSROOT="$NDK/toolchains/llvm/prebuilt/linux-x86_64/sysroot"
CLANG_RT_LIB="$NDK/toolchains/llvm/prebuilt/linux-x86_64/lib/clang/18/lib/linux/aarch64"
CLANG="${CLANG:-$(command -v clang)}"
OUT="$ROOT/core-shizuku-input/src/main/jniLibs/arm64-v8a/libuhid_bridge.so"

if [[ ! -x "$CLANG" ]]; then
    echo "clang not found" >&2
    exit 1
fi
if [[ ! -d "$SYSROOT" ]]; then
    echo "NDK sysroot not found: $SYSROOT" >&2
    exit 1
fi

mkdir -p "$(dirname "$OUT")"

"$CLANG" \
    --target=aarch64-linux-android26 \
    --sysroot="$SYSROOT" \
    -fPIC -shared -O2 -Wall -Wextra \
    -I"$SYSROOT/usr/include" \
    -L"$SYSROOT/usr/lib/aarch64-linux-android/26" \
    -L"$CLANG_RT_LIB" \
    "$ROOT/core-shizuku-input/src/main/cpp/uhid_bridge.cpp" \
    -llog -o "$OUT"

if command -v nm >/dev/null 2>&1; then
    echo "--- exported JNI symbols ---"
    nm -D "$OUT" | grep 'Java_com_sixlink_shizuku_NativeUhid_' || {
        echo "JNI symbols missing" >&2
        exit 1
    }
elif command -v readelf >/dev/null 2>&1; then
    echo "--- exported JNI symbols ---"
    readelf -Ws "$OUT" | grep 'Java_com_sixlink_shizuku_NativeUhid_' || {
        echo "JNI symbols missing" >&2
        exit 1
    }
else
    echo "no nm/readelf available to verify symbols" >&2
    exit 1
fi

echo "built: $OUT"
