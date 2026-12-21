"""Read sealed review bytes and compare historical review structure without rebinding it."""
import hashlib
import re

ORIGINAL_PIN = 'dd1bf6cafe8b243c8f102c0560e75cacaea275479856732d5fd0110e270e1839'
PREVIOUS_PIN = '300f6554741cd5f7773e5722c04ab9bcbd7cfcab7a52056ae97b1802f872914d'
POST_QA_PIN = '1b6efa2f69e3be61ce9a2b88de7f7f21d870ffe3ad71ad1541a02d5633e2611e'


def pinned_bytes(path, expected):
    """Accept a checkout's CRLF representation only when the sealed hash matches."""
    raw = path.read_bytes()
    candidates = [raw]
    if b'\r' not in raw:
        candidates.append(raw.replace(b'\n', b'\r\n'))
    for candidate in candidates:
        if hashlib.sha256(candidate).hexdigest() == expected:
            return candidate
    raise ValueError('Sealed review index hash mismatch: ' + path.name)


def validate_history(original, history):
    before, after = original['items'], history['items']
    if len(before) != len(after) or len({item['id'] for item in before}) != len(before):
        raise ValueError('Historical review inventory mismatch')
    for old, recorded in zip(before, after, strict=True):
        expected = dict(old)
        if old['id'].startswith('workflow-'):
            digest = recorded.get('sha256')
            if not isinstance(digest, str) or not re.fullmatch('[0-9a-f]{64}', digest):
                raise ValueError('Invalid historical workflow digest')
            expected.update(historicalSha256=old['sha256'], sha256=digest)
        if recorded != expected:
            raise ValueError('Historical review changed: ' + old['id'])
