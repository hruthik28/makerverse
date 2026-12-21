"""Prepare current pending review references without changing sealed historical indexes."""
import argparse
import hashlib
import json
from pathlib import Path

from evaluate import ROOT, sha, source_identity
from visual_review_integrity import ORIGINAL_PIN, PREVIOUS_PIN, pinned_bytes


def build():
    original = ROOT / 'docs/closure/visual-review.json'
    previous = ROOT / 'docs/closure/visual-review-current.json'
    review = json.loads(pinned_bytes(original, ORIGINAL_PIN))
    pinned_bytes(previous, PREVIOUS_PIN)
    for item in review['items']:
        path = ROOT / item['evidence']
        if item['id'].startswith('workflow-'):
            item['historicalSha256'] = item['sha256']
            item['sha256'] = sha(path)
        elif sha(path) != item['sha256']:
            raise ValueError('Historical image changed: ' + item['id'])
    return dict(review, schemaVersion=3, historicalIndexSha256=ORIGINAL_PIN,
                previousReviewIndexSha256=PREVIOUS_PIN, sourceIdentity=source_identity(),
                reviewPurpose='Current test source references only. Owner review remains pending. Execution evidence is recorded separately.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(build(), stream, indent=2)
        stream.write('\n')
