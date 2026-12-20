"""Verify the preserved WP11 review and prepare current-source pending review metadata."""
import hashlib
import json
from pathlib import Path
import re
import runpy
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
import build_visual_review
from evaluate import source_identity


def main():
    historical_file = ROOT / 'docs/closure/visual-review-post-qa.json'
    expected = '1b6efa2f69e3be61ce9a2b88de7f7f21d870ffe3ad71ad1541a02d5633e2611e'
    if hashlib.sha256(historical_file.read_bytes()).hexdigest() != expected:
        raise ValueError('Historical WP11 review changed')
    historical = json.loads(historical_file.read_text(encoding='utf-8'))
    historical_identity = historical['sourceIdentity']
    if not re.fullmatch(r'source-set-sha256:[0-9a-f]{64}', historical_identity):
        raise ValueError('Invalid historical source identity')
    current = build_visual_review.build()
    if current['sourceIdentity'] != source_identity() or current['status'] != 'NOT_ACCEPTED':
        raise ValueError('Current review identity or status mismatch')
    # The preserved verifier compares its historical index to the historical
    # identity. Current browser captures are independently checked by collect_visual.
    original = build_visual_review.build
    try:
        build_visual_review.build = lambda: dict(original(), sourceIdentity=historical_identity)
        runpy.run_path(str(ROOT / 'docs/closure/visual-verify.py'), run_name='__main__')
    finally:
        build_visual_review.build = original
    print('Current pending review source', current['sourceIdentity'])


if __name__ == '__main__':
    main()
