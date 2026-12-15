#!/usr/bin/env python3
"""Import only pinned, lawfully obtained local runtime files; never download."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LOCK = ROOT / 'third_party/runtime-lock.json'


def verify(path, entry):
    if path.is_symlink() or not path.is_file() or path.stat().st_size != entry['size']:
        raise ValueError(f"Missing or wrong-size resource: {entry['path']}")
    digest = hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b''):
            digest.update(chunk)
    if digest.hexdigest() != entry['sha256']:
        raise ValueError(f"SHA-256 mismatch: {entry['path']}")


def import_files(source, entries):
    with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
        stage = Path(tmp)
        if source.is_dir():
            for e in entries:
                rel = Path(e['path'])
                f = source / rel
                verify(f, e)
                out = stage / rel
                out.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(f, out)
        else:
            with zipfile.ZipFile(source) as z:
                for e in entries:
                    rel = e['path']
                    names = [n for n in z.namelist() if n in (rel, 'app/' + rel)]
                    if len(names) != 1:
                        raise ValueError(f'Missing or duplicate resource: {rel}')
                    info = z.getinfo(names[0])
                    if info.file_size != e['size'] or ((info.external_attr >> 16) & 0o170000) == 0o120000:
                        raise ValueError(f'Unexpected archive entry: {rel}')
                    out = stage / rel
                    out.parent.mkdir(parents=True, exist_ok=True)
                    with z.open(info) as src, out.open('wb') as dst:
                        shutil.copyfileobj(src, dst)
        # All bytes must pass before touching the working tree.
        for e in entries:
            verify(stage / e['path'], e)
            dest = ROOT / e['path']
            if dest.is_symlink() or not dest.parent.resolve().is_relative_to(ROOT):
                raise ValueError(f'Unsafe destination: {e["path"]}')
        for e in entries:
            dest = ROOT / e['path']
            dest.parent.mkdir(parents=True, exist_ok=True)
            (stage / e['path']).replace(dest)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('source', nargs='?', type=Path)
    p.add_argument('--check', action='store_true')
    a = p.parse_args()
    if a.check == (a.source is not None):
        p.error('choose either --check or a local source ZIP/directory')
    try:
        entries = json.loads(LOCK.read_text())['files']
        if not a.check:
            import_files(a.source, entries)
        for e in entries:
            verify(ROOT / e['path'], e)
            print('OK', e['path'])
    except (OSError, ValueError, zipfile.BadZipFile, RuntimeError) as exc:
        print(f'Runtime check failed: {exc}', file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
