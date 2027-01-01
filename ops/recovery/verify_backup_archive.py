"""Verify a pinned PostgreSQL custom archive offline. Never connects or restores."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import subprocess


def verify_archive(path, expected_sha256, command=("pg_restore", "--list")):
    if not re.fullmatch(r"[0-9a-fA-F]{64}", expected_sha256):
        raise ValueError("A separately recorded SHA-256 is required")
    path = Path(path)
    before = path.lstat()
    if not stat.S_ISREG(before.st_mode) or before.st_nlink != 1:
        raise ValueError("A regular, unlinked archive file is required")
    if path.resolve() != path.absolute():
        raise ValueError("Archive links are not allowed")
    fd = os.open(path, os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0) | getattr(os, "O_BINARY", 0))
    with os.fdopen(fd, "rb") as archive:
        opened = os.fstat(archive.fileno())
        if (opened.st_dev, opened.st_ino) != (before.st_dev, before.st_ino):
            raise ValueError("Archive identity changed")
        digest = hashlib.sha256()
        header = archive.read(5)
        if header != b"PGDMP":
            raise ValueError("A PostgreSQL custom archive is required")
        digest.update(header)
        while block := archive.read(1024 * 1024):
            digest.update(block)
        if digest.hexdigest() != expected_sha256.lower():
            raise ValueError("Archive hash mismatch")
        archive.seek(0)
        os.lseek(archive.fileno(), 0, os.SEEK_SET)
        # Suppress catalogue entries and errors, which may contain object names.
        result = subprocess.run(command, stdin=archive, stdout=subprocess.DEVNULL,
                                stderr=subprocess.DEVNULL, timeout=120, check=False)
        after = os.fstat(archive.fileno())
        current = path.lstat()
        # Compare descriptor metadata with descriptor metadata and path metadata
        # with path metadata. Windows may report different creation times for
        # the two APIs even for the same unchanged file.
        signature = lambda s: (s.st_dev, s.st_ino, s.st_nlink, s.st_size, s.st_mtime_ns, s.st_ctime_ns)
        if signature(opened) != signature(after) or signature(before) != signature(current):
            raise ValueError("Archive changed during verification")
        if result.returncode:
            raise ValueError("Archive catalogue could not be read")
    return {"sha256": digest.hexdigest(), "hashVerified": True, "catalogueReadable": True,
            "restoreVerified": False, "authorityVerified": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--archive", type=Path, required=True)
    parser.add_argument("--sha256", required=True, help="Independently recorded archive digest")
    args = parser.parse_args()
    try:
        print(json.dumps(verify_archive(args.archive, args.sha256), sort_keys=True))
        return 0
    except (ValueError, OSError, subprocess.SubprocessError):
        print(json.dumps({"status": "FAILED", "restoreVerified": False}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
