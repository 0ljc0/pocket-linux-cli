#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
root=$(pwd)
gradle --version | grep -q '^Gradle 9\.1\.0$' || { echo 'Install verified Gradle 9.1.0 first.' >&2; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
printf "rootProject.name = 'wrapper-bootstrap'\n" > "$tmp/settings.gradle"
gradle -p "$tmp" --no-daemon wrapper --gradle-version 9.1.0 --distribution-type bin
cp "$tmp/gradle/wrapper/gradle-wrapper.jar" "$root/android/gradle/wrapper/gradle-wrapper.jar"
echo 'Wrapper JAR prepared locally. The pinned distribution checksum is unchanged.'
