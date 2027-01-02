"""Read-only bootstrap discovery. Never installs trust or authenticates a receipt."""
import hashlib
import json
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(root / 'ops/readiness'))
from evaluate import read_managed_trust_pin

try:
    read_managed_trust_pin()
    pin_state = 'LOCAL_ACL_CHECK_PASSED_INDEPENDENT_APPROVAL_REQUIRED'
except (ValueError, OSError):
    pin_state = 'UNAVAILABLE_OR_UNVERIFIED'

excluded = ('.env', 'secret', 'password', 'credential', 'private', 'token',
            'schema', 'fixture', 'test', 'template', 'example')
seen, candidates, named = set(), [], []
skipped = 0

def has_signature(value):
    if isinstance(value, dict):
        return (isinstance(value.get('signature'), str)
                and bool(value['signature'].strip())
                and any(k in value for k in ('keyId', 'authorityIdentity', 'signerId'))) or any(
                    has_signature(child) for child in value.values())
    return isinstance(value, list) and any(has_signature(child) for child in value)

for base in (root / 'docs/evidence', root / 'docs/closure'):
    for path in base.rglob('*.json'):
        if path.is_relative_to(Path(__file__).resolve().parent) or path.is_symlink() or any(
                word in path.name.lower() for word in excluded):
            continue
        try:
            if path.stat().st_size > 16 * 1024 * 1024:
                skipped += 1
                continue
            raw = path.read_bytes()
            digest = hashlib.sha256(raw).digest()
            if digest in seen:
                continue
            seen.add(digest)
            data = json.loads(raw.decode('utf-8-sig'))
            if has_signature(data):
                candidates.append(path.relative_to(root).as_posix())
            if any(word in path.name.lower() for word in
                   ('trust-policy', 'admin-approval', 'fingerprint', 'bootstrap-approval')):
                named.append(path.relative_to(root).as_posix())
        except (OSError, ValueError, UnicodeError):
            skipped += 1
print(json.dumps(dict(managedPin=pin_state, uniqueJsonExamined=len(seen),
                      signatureShapeCandidates=sorted(candidates),
                      namedMaterialCandidates=sorted(named), skipped=skipped,
                      limitation='Discovery only; candidate shapes do not establish trust or authorization.')))
