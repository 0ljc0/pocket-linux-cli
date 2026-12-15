#!/bin/sh
# Compare a clean upstream build to the embedded, unmodified executable.
set -eu
cd "$(dirname "$0")/.."
project=$(pwd)
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
rev=9579d94e039702515e4bd5d488b7b4e68d63f906
git clone --no-checkout https://github.com/kevmo314/wechat-cli.git "$dir/src"
cd "$dir/src"
git checkout --detach "$rev"
test "$(git rev-parse HEAD)" = "$rev"
go version
go mod download
go mod verify
go vet ./...
go test ./...
CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -buildvcs=false -trimpath -ldflags='-s -w' -o "$dir/wechat" .
sha256sum "$dir/wechat"
cmp "$dir/wechat" "$project/android/app/src/main/assets/wechat-arm64" && echo 'Binary matches'
