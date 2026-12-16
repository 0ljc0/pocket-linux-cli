#!/usr/bin/env python3
"""Component timings only. No Android, PRoot, real account or online request.
Run from the repository root with the private runtime imported.
"""
import base64
import fcntl
import hashlib
import json
import math
import os
from pathlib import Path
import platform
import pty
import select
import shutil
import statistics
import struct
import subprocess
import tarfile
import tempfile
import termios
import time

root = Path(__file__).resolve().parents[1]
assets = root / "android/app/src/main/assets"
image = assets / "ubuntu-arm64.tgz"
binary = assets / "wechat-arm64"
clock = time.perf_counter_ns
emulator = [] if platform.machine() in ("arm64", "aarch64") else [shutil.which("qemu-aarch64") or "qemu-aarch64"]


def validate():
    locked = json.loads((root / "third_party/runtime-lock.json").read_text())["files"]
    for item in locked:
        path = root / item["path"]
        assert hashlib.sha256(path.read_bytes()).hexdigest() == item["sha256"], path.name


def run():
    validate()
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        unpacked = work / "ubuntu"
        local = work / "fixture"
        local.mkdir()
        with tarfile.open(image) as tgz:
            # Only data files needed by dpkg. Never unpack the guest over the host.
            for item in tgz:
                if not (item.name.startswith("usr/lib/aarch64-linux-gnu/") or item.name == "usr/bin/dpkg"):
                    continue
                if item.isfile() or (item.issym() and '/' not in item.linkname):
                    tgz.extract(item, path=unpacked, filter="data")
        (unpacked / 'lib').symlink_to("usr/lib")
        (unpacked / "usr/lib/ld-linux-aarch64.so.1").symlink_to("aarch64-linux-gnu/ld-linux-aarch64.so.1")
        cli = work / "wechat"
        shutil.copyfile(binary, cli)
        cli.chmod(0o700)
        base = emulator + [str(cli), "--config-dir", str(local), "--profile", "tablet"]
        env = {"HOME": tmp, "LANG": "C.UTF-8", "TERM": "xterm-256color",
               "GOMAXPROCS": "2", "COLORFGBG": "15;0", "COLORTERM": "truecolor", "PATH": os.environ["PATH"]}
        def cli_run(args):
            return subprocess.run(base + args, env=env, capture_output=True, timeout=15)
        assert not json.loads(cli_run(["status"]).stdout)["logged_in"]
        # The negative read test has no account, so upstream cannot open a session.
        missing = cli_run(["read", "--json"])
        assert missing.returncode != 0 and b"not logged in natively" in missing.stderr
        state = local / "native/state.json"
        state.write_text("{")
        malformed = cli_run(["read","--json"])
        assert malformed.returncode != 0 and b"invalid native state.json" in malformed.stderr
        state.write_text('{"account":{"profile":"android-tablet"}}')
        invalid = cli_run(["read","--json"])
        assert invalid.returncode != 0 and b"invalid or unsupported native session" in invalid.stderr
        state.unlink()
        zeros = lambda n: base64.b64encode(bytes(n)).decode()
        tablet = local / "profiles/tablet/native"
        tablet.mkdir(parents=True)
        account = dict(host="long.weixin.qq.com", profile="android-tablet", username="fixture",
                       device=zeros(16), uin=1, cookie="", session_key=zeros(16),
                       request_key=zeros(24), response_key=zeros(24))
        (tablet / "state.json").write_text(json.dumps({"account": account}))
        assert json.loads(cli_run(["status"]).stdout)["logged_in"]
        (tablet / "state.json").rename(state)
        folder = state.parent / "batches"
        folder.mkdir(exist_ok=True)
        msgs = [dict(id=str(i), peer="peer", timestamp=1000+i, type=1, text=f"line-{i}",
                     to="fixture", **{"from":"peer"}) for i in range(100)]
        (folder / "00000000000000000001-a.json").write_text(json.dumps({"owner":"fixture","messages":msgs}))
        print("PASS missing, malformed, invalid, profiles/tablet, legacy root", flush=True)
        def tui(term):
            fd, slave = pty.openpty()
            fcntl.ioctl(fd,termios.TIOCSWINSZ,struct.pack("HHHH",26,80,0,0))
            def control():
                os.setsid()
                fcntl.ioctl(0,termios.TIOCSCTTY,0)
            now = clock()
            proc = subprocess.Popen(base+["tui","--offline"],env={**env,"TERM":term},stdin=slave,stdout=slave,
                                    stderr=slave,preexec_fn=control)
            os.close(slave)
            out = b""
            try:
                while clock()-now < 15_000_000_000:
                    if select.select([fd],[],[],0.2)[0]:
                        out += os.read(fd,65536)
                        if b"CONVERSATIONS" in out and b"line-99" in out:
                            done = clock()
                            assert b"\x1b[?1049h" in out and b"WeChat" in out
                            assert b"38;2;" in out
                            assert (b"\x1b]11;?" in out) == (term == "xterm-256color")
                            assert (b"\x1b[6n" in out) == (term == "xterm-256color")
                            os.write(fd,b"\x11")
                            assert proc.wait(timeout=10) == 0
                            return (done-now)/1e6
                raise RuntimeError("no rendered conversation")
            finally:
                if proc.poll() is None:
                    proc.kill()
                    proc.wait()
                os.close(fd)
        rows = []
        for i in range(16):
            start = clock()
            arch = subprocess.check_output(emulator+[str(unpacked/"usr/bin/dpkg"),"--print-architecture"],
                                           env={**env,"QEMU_LD_PREFIX":str(unpacked)},timeout=15)
            end_arch = clock()
            assert arch.strip() == b"arm64"
            assert b"wechat-cli 0.3.0" in cli_run(["version"]).stdout
            end_version = clock()
            assert json.loads(cli_run(["status"]).stdout)["logged_in"]
            end_status = clock()
            assert state.is_file()
            end_presence = clock()
            modes = ["xterm-256color","tmux-256color"]
            if i % 2:
                modes.reverse()
            runs = {mode:tui(mode) for mode in modes}
            if i == 0:
                continue
            row = {"dpkg":(end_arch-start)/1e6, "version":(end_version-end_arch)/1e6,
                   "status":(end_status-end_version)/1e6, "old_probes":(end_status-start)/1e6,
                   "presence":(end_presence-end_status)/1e6, "tui_old":runs["xterm-256color"],
                   "tui_fast":runs["tmux-256color"]}
            rows.append(row)
            print(json.dumps({k:round(v,3) for k,v in row.items()}),flush=True)
        for k in rows[0]:
            values = sorted(row[k] for row in rows)
            print(f"{k} n={len(values)} p50_ms={statistics.median(values):.3f} p95_ms={values[math.ceil(.95*len(values))-1]:.3f}")


if __name__ == "__main__":
    run()
