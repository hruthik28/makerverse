"""Verify sealed WP11 history and current pending references independently."""
import json
from pathlib import Path
import re
import runpy
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
import build_visual_review
from evaluate import source_identity
from visual_review_integrity import ORIGINAL_PIN, PREVIOUS_PIN, POST_QA_PIN, pinned_bytes, validate_history


def main():
    directory = ROOT / 'docs/closure'
    original = json.loads(pinned_bytes(directory / 'visual-review.json', ORIGINAL_PIN))
    pinned_bytes(directory / 'visual-review-current.json', PREVIOUS_PIN)
    historical = json.loads(pinned_bytes(directory / 'visual-review-post-qa.json', POST_QA_PIN))
    if (historical['historicalIndexSha256'] != ORIGINAL_PIN or
            historical['previousReviewIndexSha256'] != PREVIOUS_PIN or
            not re.fullmatch(r'source-set-sha256:[0-9a-f]{64}', historical['sourceIdentity'])):
        raise ValueError('Invalid historical review identity')
    validate_history(original, historical)
    current = build_visual_review.build()
    validate_history(original, current)
    if current['sourceIdentity'] != source_identity() or current['status'] != 'NOT_ACCEPTED':
        raise ValueError('Current review identity or status mismatch')
    verify_png = runpy.run_path(str(directory / 'visual-verify.py'))['verify_png']
    for review in (historical, current):
        seen = set()
        for item in review['items']:
            path = (ROOT / item['evidence']).resolve()
            if not path.is_relative_to(ROOT) or not path.is_file() or item['id'] in seen:
                raise ValueError('Invalid review reference')
            if not item['id'].startswith('workflow-'):
                verify_png(path, item.get('viewport'))
            if item['disposition'] != 'PENDING' or any(item[k] is not None for k in ('reviewer', 'reviewedAt', 'notes')):
                raise ValueError('Owner disposition belongs in the controlled owner record')
            seen.add(item['id'])
        if not seen or review['status'] != 'NOT_ACCEPTED':
            raise ValueError('Invalid review status')
    print(f"Verified {len(current['items'])} pending WP11 references", current['sourceIdentity'])


if __name__ == '__main__':
    main()
