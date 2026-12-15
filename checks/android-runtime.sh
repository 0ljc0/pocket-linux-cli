#!/bin/bash
# Use a disposable ARM64 Android emulator (API >=26), never a personal phone.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME}" "${ANDROID_SERIAL:?Set ANDROID_SERIAL}"
[[ "$ANDROID_SERIAL" == emulator-* ]] || { echo "For emulators only"; exit 2; }
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
top=android/app/src/main
base=com/pocketlinux/pocket_linux
kt=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2" -name 'kotlin-stdlib-2.3.20.jar' -print -quit)
classes=build/app/intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes
and="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir -p "$temp/bin/$base"
cp "$classes/$base"/{Pty,Problem,CliSession*,CliEnvironment*}.class "$temp/bin/$base/"
javac --release 11 -classpath "$and:$kt:$classes" -d "$temp/bin" "$top/java/$base/UbuntuImage.java" checks/RuntimeProbe.java
d8 --min-api 26 --lib "$and" --output "$temp/check.jar" "$temp/bin/$base/"*.class "$kt"
if [[ "${COMPILE_ONLY:-0}" == 1 ]];then cp "$temp/check.jar" "$CHECK_DST";exit 0;fi
adb shell 'test "$(getprop ro.product.cpu.abi)" = arm64-v8a && mkdir /data/local/tmp/pl-check'
adb push "$temp/check.jar" "$top"/jniLibs/arm64-v8a/*.so "$top"/assets/{ubuntu-arm64.tgz,cacert.pem,wechat-arm64} /data/local/tmp/pl-check/
adb shell 'cd /data/local/tmp/pl-check && chmod 755 *.so && CLASSPATH=/data/local/tmp/pl-check/check.jar app_process -Djava.library.path=/data/local/tmp/pl-check:/system/lib64:/vendor/lib64 /system/bin com.pocketlinux.pocket_linux.RuntimeProbe'
