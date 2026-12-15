#!/bin/sh
set -eu
cd "$(dirname "$0")/../android/app/src/main"
NDK=${ANDROID_NDK_HOME:-${ANDROID_HOME:?set ANDROID_HOME}/ndk/28.2.13676358}
CC="$NDK/toolchains/llvm/prebuilt/${NDK_HOST:-linux-x86_64}/bin/aarch64-linux-android24-clang"
mkdir -p jniLibs/arm64-v8a
"$CC" -shared -fPIC -Wall -Wextra -Werror -O2 -D_FORTIFY_SOURCE=2 -fstack-protector-strong \
  -Wl,-z,relro,-z,now,-z,max-page-size=16384,-soname,libpocket_pty.so,--no-undefined -s \
  cpp/pocket_pty.c -o jniLibs/arm64-v8a/libpocket_pty.so
