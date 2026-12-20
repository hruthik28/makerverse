"""Check local source defaults without connecting to any environment."""
import argparse
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
checks = [
    ('clock-initial-fence', 'backend/src/main/resources/db/migration/V7__durable_database_clock_watermark.sql',
     "VALUES (TRUE, 'FENCED')"),
    ('clock-rejects-untrusted', 'backend/src/main/resources/db/migration/V7__durable_database_clock_watermark.sql',
     "control.lifecycle_state"),
    ('paper-default-off', 'backend/src/main/resources/application.yml',
     '${MAKERVERSE_PAPER_INTEGRATION_ENABLED:false}'),
    ('paper-compose-default-off', 'compose.yaml', '${MAKERVERSE_PAPER_INTEGRATION_ENABLED:-false}'),
    ('paper-disposable-controller', 'backend/src/main/java/com/makerverse/platform/projects/PaperProjectController.java',
     '@Profile("makerverse-disposable-e2e")'),
    ('paper-disposable-wiring', 'backend/src/main/java/com/makerverse/platform/projects/PaperProjectIntegrationConfiguration.java',
     '@Profile("makerverse-disposable-e2e")'),
]
parser = argparse.ArgumentParser()
parser.add_argument('--output', type=Path, required=True)
args = parser.parse_args()
results = []
for name, file, expected in checks:
    data = (ROOT / file).read_bytes()
    if expected not in data.decode('utf-8-sig'):
        raise ValueError('Boundary check failed: ' + name)
    results.append(dict(check=name, path=file, sha256=hashlib.sha256(data).hexdigest(), result='PASS'))
with args.output.open('x', encoding='utf-8') as stream:
    json.dump(dict(scope='static-local-source-only', checks=results, targetObserved=False), stream, indent=2)
    stream.write('\n')
print('PASS', len(results), 'static boundary checks. No target connection.')
