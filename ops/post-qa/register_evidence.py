"""Register supplementary QA links without changing any authoritative records."""
import argparse
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser()
parser.add_argument('package', type=Path)
args = parser.parse_args()
package = args.package.resolve()
if not package.is_relative_to(ROOT / 'docs/evidence'):
    raise ValueError('Package must be inside docs/evidence')
live = ROOT / 'ops/readiness/evidence.json'
graph = ROOT / 'docs/closure/POST_QA_EVIDENCE_GRAPH.json'
original = live.read_bytes()
data = json.loads(original.decode('utf-8-sig'))
if 'supplementaryEvidence' in data:
    raise ValueError('Supplementary evidence is already registered')
snapshot = package / 'authoritative-evidence-before.json'
with snapshot.open('xb') as stream:
    stream.write(original)
entry = dict(path=graph.relative_to(ROOT).as_posix(),
             sha256=hashlib.sha256(graph.read_bytes()).hexdigest(),
             scope='supplementary-only', acceptanceEffect='none')
text = original.decode('utf-8-sig').rstrip()
if not text.endswith('}'):
    raise ValueError('Unexpected evidence graph format')
updated = text[:-1] + ',\n  "supplementaryEvidence": ' + json.dumps(entry, indent=2) + '\n}\n'
parsed = json.loads(updated)
if {k: v for k, v in parsed.items() if k != 'supplementaryEvidence'} != data:
    raise ValueError('Authoritative evidence records changed')
live.write_text(updated, encoding='utf-8', newline='')
print('REGISTERED supplementary graph; authoritative records unchanged')
