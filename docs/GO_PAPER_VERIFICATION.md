# Paper domain verification

## Local correction

The PDF exporter now uses the same bottom-origin placement coordinates as the
layout assessment. Previously it inverted the Y coordinate as if it were an
SVG coordinate, which mirrored the printed net and displaced it relative to
asymmetric sheet margins. PDF panel labels now follow the SVG glyph convention
before applying the placement rotation.

The regression test checks PDF line and label coordinates on asymmetric sheets
with both zero and 90-degree net rotation. The focused Maven run passed 46
tests without failures, errors or skips. This is local domain verification.
No Paper endpoint, UI, runtime flag or shared capability was activated.

## Historical provenance

The read-only `python ops/ci/audit_paper_git_objects.py` scan found one local
Git blob matching the sealed manifest's source hash and no reachable commit
associating that blob with the recorded path. The registry value still differs
from the manifest. A matching blob establishes byte identity only and cannot
establish execution custody. The audit reports no gate acceptance.

The historical manifest, registry and historical evidence remain unchanged.
OD-PAPER-05 and separate Paper activation authorization remain outstanding.
The matching blob does not establish the original execution source or
clean-checkout availability.
