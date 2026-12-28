"""Bind local requirement mappings to a newly completed regression."""
import argparse
import json
from pathlib import Path

from evaluate import ROOT, load, sha, source_identity
from validate_offline import extract, validate

parser = argparse.ArgumentParser()
parser.add_argument('--run-record', required=True, type=Path)
parser.add_argument('--log', required=True, type=Path)
parser.add_argument('--output', required=True, type=Path)
parser.add_argument('--validator-log', required=True, type=Path)
parser.add_argument('--validation-record', required=True, type=Path)
args = parser.parse_args()
run_path, log_path = args.run_record.resolve(), args.log.resolve()
run = load(run_path)
identity = source_identity()
if (run.get('exitCode') != 0 or run.get('logSha256', '').lower() != sha(log_path)
        or run.get('sourceIdentityBeforeRun') != identity or run.get('sourceIdentityAfterRun') != identity):
    parser.exit(1, 'A complete current regression is required.\n')
record_path = run_path.relative_to(ROOT).as_posix()
log = log_path.relative_to(ROOT).as_posix()
data = load(ROOT / 'ops/readiness/evidence.json')
if load(ROOT / 'ops/readiness/requirements.json').get('schemaVersion') == 3:
    for gid in ('paper-runtime', 'shared-assistance-implementation', 'shared-workflow-implementation'):
        if any(record['gate'] == gid for record in data['records']):
            parser.exit(1, 'Unexpected preexisting included-capability evidence.\n')
        data['records'].append(dict(id='local-' + gid, gate=gid, status='PASS_LOCAL',
                                    scope='local', provenance='current'))
validation = extract(args.validator_log)
validate(validation)
with args.validation_record.open('x', encoding='utf-8') as output:
    json.dump(validation, output, indent=2)
    output.write('\n')
for record in data['records']:
    record.update(verifiedAt=run['endUtc'], sourceIdentity=identity, runRecord=record_path, log=log,
                  artifacts=[dict(path=record_path, sha256=sha(run_path)), dict(path=log, sha256=sha(log_path))])
    if record['gate'] == 'evidence-and-release':
        vr, vl = args.validation_record.resolve(), args.validator_log.resolve()
        record.update(validationRecord=vr.relative_to(ROOT).as_posix(), validatorLog=vl.relative_to(ROOT).as_posix())
        record['artifacts'].extend(dict(path=p.relative_to(ROOT).as_posix(), sha256=sha(p)) for p in (vr, vl))
with args.output.open('x', encoding='utf-8') as output:
    json.dump(data, output, indent=2)
    output.write('\n')
