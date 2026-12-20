"""Verify review references without changing owner decisions."""
import hashlib
import json
import re
import struct
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def verify_png(path, viewport):
    data = path.read_bytes()
    if data[:8] != b'\x89PNG\r\n\x1a\n':
        raise ValueError('Invalid PNG signature')
    pos, dimensions, ended = 8, None, False
    while pos < len(data):
        if pos + 12 > len(data):
            raise ValueError('Truncated PNG')
        length = int.from_bytes(data[pos:pos+4], 'big')
        kind = data[pos+4:pos+8]
        end = pos + 12 + length
        if end > len(data) or zlib.crc32(data[pos+4:end-4]) != int.from_bytes(data[end-4:end], 'big'):
            raise ValueError('Invalid PNG chunk')
        if kind == b'IHDR':
            if dimensions or length != 13:
                raise ValueError('Invalid PNG header')
            dimensions = struct.unpack('>II', data[pos+8:pos+16])
        if kind == b'IEND':
            ended = True
            break
        pos = end
    if not dimensions or not ended or end != len(data):
        raise ValueError('Incomplete PNG')
    match = re.fullmatch(r'(\d+)x(\d+)', str(viewport))
    if match and (dimensions[0] != int(match[1]) or dimensions[1] < int(match[2])):
        raise ValueError('PNG dimensions inconsistent with viewport')


def main():
    historical_path = ROOT / "docs/closure/visual-review.json"
    historical = json.loads(historical_path.read_text(encoding="utf-8"))
    manifest = json.loads((ROOT / 'docs/evidence/blocker-resolution-20261219/manifest.json').read_text(encoding='utf-8-sig'))
    pinned = next(a['sha256'] for a in manifest['artifacts'] if a['path'] == 'docs/closure/visual-review.json')
    if hashlib.sha256(historical_path.read_bytes()).hexdigest() != pinned:
        raise ValueError('Historical review index changed')
    # The earlier index is preserved. A new record describes current source
    # references without changing the provenance of any historical capture.
    previous = ROOT / 'docs/closure/visual-review-current.json'
    if hashlib.sha256(previous.read_bytes()).hexdigest() != '300f6554741cd5f7773e5722c04ab9bcbd7cfcab7a52056ae97b1802f872914d':
        raise ValueError('Previous review index changed')
    review = json.loads((ROOT / 'docs/closure/visual-review-post-qa.json').read_text(encoding='utf-8'))
    sys.path.insert(0, str(ROOT / 'ops/readiness'))
    from build_visual_review import build
    if review != build():
        raise ValueError('Current review provenance mismatch')
    if review['historicalIndexSha256'] != pinned or len(review['items']) != len(historical['items']):
        raise ValueError('Historical review index mismatch')
    for old, current in zip(historical['items'], review['items'], strict=True):
        expected = dict(old)
        if old['id'].startswith('workflow-'):
            expected['historicalSha256'] = old['sha256']
            expected['sha256'] = hashlib.sha256((ROOT / old['evidence']).read_bytes()).hexdigest()
        if current != expected:
            raise ValueError('Unexpected review change: ' + old['id'])
    seen = set()
    for item in review["items"]:
        path = (ROOT / item["evidence"]).resolve()
        if not path.is_relative_to(ROOT) or not path.is_file():
            raise ValueError("Invalid evidence path: " + item["id"])
        if item["id"] in seen or hashlib.sha256(path.read_bytes()).hexdigest() != item["sha256"]:
            raise ValueError("Duplicate ID or changed evidence: " + item["id"])
        if path.suffix.lower() == '.png':
            verify_png(path, item['viewport'])
        if item['id'].startswith(('archive-', 'current-')) and not re.fullmatch(
                r'source-set-sha256:[0-9a-f]{64}', item.get('sourceIdentity', '')):
            raise ValueError('Missing capture source identity')
        if item["disposition"] != "PENDING" or any(item[k] is not None for k in ("reviewer", "reviewedAt", "notes")):
            raise ValueError("Owner disposition belongs in the controlled owner record")
        seen.add(item["id"])
    if not seen or review["status"] != "NOT_ACCEPTED":
        raise ValueError("Invalid review status")
    print(f"Verified {len(seen)} pending WP11 items")


if __name__ == "__main__":
    main()
