#!/usr/bin/env python3
"""Reject private artifacts in a release staging tree or Git index."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
RUNTIME = {e['path'] for e in json.loads((ROOT / 'third_party/runtime-lock.json').read_text())['files']}
SECRET = re.compile(rb'-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}|AKIA[0-9A-Z]{16}')
BAD_EXT = {'.jks', '.keystore', '.p12', '.pfx', '.key', '.pass', '.apk', '.aab', '.apks', '.zip', '.tgz', '.so', '.jar'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--staged', action='store_true', help='inspect Git index instead of files on disk')
    args = parser.parse_args()
    if args.staged:
        names = subprocess.check_output(['git', 'ls-files', '-z'], cwd=ROOT).decode().split('\0')
        names = [n for n in names if n]
    else:
        names = [p.relative_to(ROOT).as_posix() for p in ROOT.rglob('*')
                 if (p.is_file() or p.is_symlink()) and not set(p.relative_to(ROOT).parts) & {'.git', '.dart_tool', 'build', '.gradle', '__pycache__'}]
    failures = []
    for name in names:
        p = Path(name)
        if (name in RUNTIME or p.suffix.lower() in BAD_EXT or name.endswith('.tar.gz')
                or p.name in {'state.json', 'login.json', 'code.png', 'key.properties', 'local.properties'}
                or (p.name.startswith('.env') and p.name != '.env.example')
                or any(part in {'pocket-wechat', 'new-login', 'runtime-local'} or part.startswith(('signing', 'private')) for part in p.parts)):
            failures.append(f'Forbidden artifact: {name}')
            continue
        f = ROOT / name
        if args.staged:
            data = subprocess.check_output(['git', 'show', ':' + name], cwd=ROOT)
        else:
            if f.is_symlink():
                failures.append(f'Symlink: {name}')
                continue
            data = f.read_bytes()
        if len(data) > 5 * 1024 * 1024:
            failures.append(f'Unexpected large file: {name}')
        if SECRET.search(data):
            failures.append(f'Possible secret: {name}')
    for msg in failures:
        print(msg, file=sys.stderr)
    if failures:
        return 1
    print(f'PASS: {len(names)} files; no blocked artifacts or known secret patterns.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
