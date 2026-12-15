#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
s=$(mktemp -d)
trap 'rm -rf "$s"' EXIT
src=android/app/src/main
javac -d "$s" "$src"/java/com/pocketlinux/pocket_linux/UbuntuImage.java checks/ImageTest.java
java -cp "$s" ImageTest "$src"/assets/ubuntu-arm64.tgz "$s/new"
python3 - "$s/new" "$src"/assets/ubuntu-arm64.tgz <<'PY'
from pathlib import Path
import os,sys,tarfile
root=Path(sys.argv[1])
with tarfile.open(sys.argv[2]) as t:
    for m in t:
        f=root/m.path
        if m.isfile():
            assert f.is_file() and f.read_bytes()==t.extractfile(m).read(),m.path
            assert (f.stat().st_mode & 0o111)==(m.mode & 0o111)
        if m.isdir(): assert f.is_dir()
        if m.issym(): assert os.readlink(f)==m.linkname
    assert len(t.getmembers())==3413
print("PASS: 3413 entries, byte contents, executable bits and symbolic links")
PY
