"""Compare reachable Java Git blobs with the recorded Paper source fingerprint."""
import hashlib
import json
import subprocess

EXPECTED = "3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65"


def main():
    listing = subprocess.check_output(
        ["git", "rev-list", "--all", "--objects"], text=True, encoding="utf-8", errors="replace"
    )
    objects = {line.split(" ", 1)[0] for line in listing.splitlines() if " " in line and line.endswith(".java")}
    process = subprocess.Popen(["git", "cat-file", "--batch"], stdin=subprocess.PIPE, stdout=subprocess.PIPE)
    matches = []
    try:
        for oid in sorted(objects):
            process.stdin.write((oid + "\n").encode())
            process.stdin.flush()
            header = process.stdout.readline().split()
            if len(header) != 3:
                raise RuntimeError("Invalid Git object header")
            data = process.stdout.read(int(header[2]))
            if process.stdout.read(1) != b"\n":
                raise RuntimeError("Invalid Git object boundary")
            if header[1] != b"blob":
                continue
            crlf = data.replace(b"\r\n", b"\n").replace(b"\n", b"\r\n")
            for form, content in (("raw", data), ("crlf", crlf)):
                if hashlib.sha256(content).hexdigest() == EXPECTED:
                    matches.append({"gitObject": oid, "representation": form})
    finally:
        process.stdin.close()
        process.wait()
    print(json.dumps({"expectedSha256": EXPECTED, "reachableJavaObjects": len(objects),
                      "matches": matches, "scope": "Reachable Git Java blobs, raw and CRLF representations",
                      "custodyVerified": False}, indent=2))


if __name__ == "__main__":
    main()
