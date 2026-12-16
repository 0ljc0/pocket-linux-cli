#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
kt=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2" -name 'kotlin-stdlib-2.3.20.jar' -print -quit)
classes=build/app/intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
javac --release 17 -cp "$kt:$classes" -d "$temp" checks/PolicyTest.java
java -cp "$kt:$classes:$temp" com.pocketlinux.pocket_linux.PolicyTest
