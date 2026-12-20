"""Prepare a current pending review index while retaining the historical index."""
import argparse
import json
from pathlib import Path

from evaluate import ROOT, load, sha, source_identity


def build():
    original = ROOT / 'docs/closure/visual-review.json'
    previous = ROOT / 'docs/closure/visual-review-current.json'
    if sha(previous) != '300f6554741cd5f7773e5722c04ab9bcbd7cfcab7a52056ae97b1802f872914d':
        raise ValueError('Previous review index changed')
    review = load(original)
    for item in review['items']:
        path = ROOT / item['evidence']
        if item['id'].startswith('workflow-'):
            item['historicalSha256'] = item['sha256']
            item['sha256'] = sha(path)
        elif sha(path) != item['sha256']:
            raise ValueError('Historical image changed: ' + item['id'])
    return dict(review, schemaVersion=3, historicalIndexSha256=sha(original),
                previousReviewIndexSha256=sha(previous), sourceIdentity=source_identity(),
                reviewPurpose='Current test source references only. Owner review remains pending. Execution evidence is recorded separately.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(build(), stream, indent=2)
        stream.write('\n')
