"""Local timing summary. One saved diagnostic file per attempt, newest run only."""
import argparse
from collections import Counter, defaultdict
from math import ceil
from pathlib import Path
import re
from statistics import median

HEADER = re.compile(
    r"^\s*run=(\d+) scene=(\w+) result=(\w+) elapsed_ms=([0-9]+\.[0-9]+) "
    r"proot=(\d+) read=(\d+) hit=(\d+) qr=(\d+)\s*$", re.M | re.ASCII
)
FIELD = re.compile(r"\s+([a-z0-9_.]+)=(\d+\.\d+) ms\s*")
PHASES = ("to_chat_frame", "environment", "sha256", "ubuntu.arch", "cli.version",
          "proot.spawn", "login.local", "sync.read", "tui.tty", "tui.frame")


def newest(text):
    m = HEADER.search(text)
    if not m:
        return "unrecognized", {}
    _, scene, status, _, count, reads, hit, qr = m.groups()
    values = {}
    for line in text[m.end():].strip("\r\n").splitlines():
        match = FIELD.fullmatch(line)
        if not match:
            break
        if match[1] in PHASES:
            values[match[1]] = float(match[2])
    if scene not in ("cold", "resume"):
        return "other_scene", {}
    if status != "frame" or "to_chat_frame" not in values:
        return scene + "_no_frame", {}
    if qr != "0":
        return scene + "_qr", {}
    if scene == "cold" and (count, reads, hit) != ("2", "1", "1"):
        return "cold_other_path", {}
    if scene == "resume" and (count, reads) != ("0", "0"):
        return "resume_other_path", {}
    return scene, values


def main():
    parser = argparse.ArgumentParser(description="汇总本机启动诊断，每份只读最新一条。")
    parser.add_argument("files", type=Path, nargs="+", help="单次导出的诊断文本，或包含 txt 的目录")
    args = parser.parse_args()
    files = {f.resolve() for p in args.files for f in (p.glob("*.txt") if p.is_dir() else [p])}
    if not files:
        parser.error("没有诊断文件")
    totals = Counter()
    data = defaultdict(list)
    for path in files:
        try:
            group, vals = newest(path.read_text(encoding="utf-8-sig"))
        except (OSError, UnicodeError):
            totals["unreadable"] += 1
            continue
        totals[group] += 1
        for phase, value in vals.items():
            data[group, phase].append(value)
    print("文件和分组计数", len(files), dict(sorted(totals.items())))
    for group in ("cold", "resume"):
        for phase in PHASES:
            v = sorted(data[group, phase])
            if v:
                print(f"{group:7} {phase:16} n={len(v)} p50={median(v):.3f} ms "
                      f"p95={v[ceil(len(v)*.95)-1]:.3f} ms")
    if not (totals["cold"] or totals["resume"]):
        print("没有符合条件的聊天帧样本。请确认采集时间和场景。")


if __name__ == "__main__":
    main()
