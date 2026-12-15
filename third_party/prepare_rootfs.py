"""Prepare the bundled Ubuntu archive for unpacking under an Android app UID."""

import argparse
import gzip
import hashlib
from pathlib import Path
import tarfile


UPSTREAM_SHA256 = "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"


def prepare(source: Path, destination: Path) -> None:
    with source.open("rb") as archive:
        if hashlib.file_digest(archive, "sha256").hexdigest() != UPSTREAM_SHA256:
            raise ValueError("Ubuntu Base archive checksum does not match the pinned release.")
    with (
        tarfile.open(source) as original,
        destination.open("wb") as output,
        gzip.GzipFile(filename="", mode="wb", fileobj=output, mtime=0) as compressed,
        tarfile.open(fileobj=compressed, mode="w") as bundled,
    ):
        for entry in original:
            if entry.islnk():
                target = original.getmember(entry.linkname)
                if not target.isfile():
                    raise ValueError(f"Unexpected hard-link target: {entry.linkname}")
                with original.extractfile(target) as payload:
                    entry.type = tarfile.REGTYPE
                    entry.linkname = ""
                    entry.size = target.size
                    bundled.addfile(entry, payload)
            elif entry.isfile():
                with original.extractfile(entry) as payload:
                    bundled.addfile(entry, payload)
            else:
                bundled.addfile(entry)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    prepare(args.source, args.destination)
