"""Seal focused local evidence and verify its inventory without overwriting history."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import shutil
import sys
import uuid

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT/'ops/readiness'))
from evaluate import source_identity
from automation_identity import automation_identity


def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def load(p): return json.loads(p.read_text(encoding='utf-8-sig'))


def seal(run, baseline, pin):
    run = run.resolve()
    if run.parent != (ROOT/'docs/evidence').resolve() or not run.name.startswith('technical-local-'):
        raise ValueError('Unexpected run path')
    log = (run/'runner.log').read_text(encoding='utf-8-sig')
    if 'Traceback (most recent call last)' in log or 'Focused technical measurement failed' in log or ' Removed' not in log:
        raise ValueError('Successful scoped cleanup not established')
    http = load(run/'http-db.json'); scene = load(run/'scene.json')
    if http['reliability']['revisionBefore'] != http['reliability']['revisionAfter'] or not scene['results']:
        raise ValueError('Incomplete measurement')
    out = ROOT/'docs/evidence'/('technical-evidence-'+uuid.uuid4().hex)
    out.mkdir(exist_ok=False)
    for name in ('http-db.json','scene.json','runner.log','vite.log','studios.json','resource-summary.json'):
        shutil.copyfile(run/name,out/name)
    for p in HERE.iterdir():
        if p.is_file() and p.suffix in ('.py','.tsx','.cjs','.json'):
            shutil.copyfile(p,out/p.name)
    shutil.copyfile(ROOT/'backend/Dockerfile',out/'backend-Dockerfile')
    for source, name in [(ROOT/'backend/target/technical-dependency-tree.txt','maven-tree.txt'),
                         (ROOT/'docs/evidence/technical-dependencies-osv-20261219.json','osv.json'),
                         (ROOT/'docs/evidence/technical-npm-audit-20261219.json','npm-audit.json')]:
        shutil.copyfile(source,out/name)
    baseline = baseline.resolve()
    if baseline.parent.parent != (ROOT/'docs/evidence').resolve() or baseline.name != 'assessment.json':
        raise ValueError('Unexpected assessment path')
    if sha(baseline.parent/'manifest.json') != pin:
        raise ValueError('Assessment manifest pin mismatch')
    from importlib.util import spec_from_file_location, module_from_spec
    spec = spec_from_file_location('assess', ROOT/'ops/ai-only/assess.py')
    assessment = module_from_spec(spec); spec.loader.exec_module(assessment)
    assessment.verify(baseline.parent, pin)
    previous = load(baseline)
    if previous['sourceIdentity'] != source_identity() or previous['automationIdentity'] != automation_identity():
        raise ValueError('Baseline identities changed; canonical verification required')
    shutil.copyfile(baseline,out/'baseline-assessment.json')
    files = [dict(path=p.name, bytes=p.stat().st_size, sha256=sha(p)) for p in sorted(out.iterdir())]
    manifest = dict(schemaVersion=1, scope='local-technical-evidence', createdAt=dt.datetime.now(dt.timezone.utc).isoformat(),
                    sourceIdentity=source_identity(), automationIdentity=automation_identity(),
                    buildDefinitionSha256=sha(ROOT/'backend/Dockerfile'),
                    baselineManifestSha256=pin,
                    gateTransitions=[], artifacts=files)
    (out/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(dict(directory=str(out), sha256=sha(out/'manifest.json'))))


def verify(directory, pin):
    directory = directory.resolve(); path = directory/'manifest.json'
    if sha(path) != pin: raise ValueError('Manifest pin mismatch')
    manifest = load(path); rows = manifest['artifacts']
    names = [r['path'] for r in rows]
    if len(set(names)) != len(names) or any(Path(n).name != n for n in names):
        raise ValueError('Invalid artifact names')
    if {p.name for p in directory.iterdir()} != set(names)|{'manifest.json'}:
        raise ValueError('Inventory mismatch')
    for row in rows:
        p = directory/row['path']
        if p.is_symlink() or p.stat().st_size != row['bytes'] or sha(p) != row['sha256']:
            raise ValueError('Artifact mismatch: '+p.name)
    if manifest['sourceIdentity'] != source_identity() or manifest['automationIdentity'] != automation_identity():
        raise ValueError('Current source or automation differs')
    if manifest['buildDefinitionSha256'] != sha(ROOT/'backend/Dockerfile'):
        raise ValueError('Current backend build definition differs')
    print(json.dumps(dict(verified=True, artifacts=len(rows), sourceIdentity=manifest['sourceIdentity'])))


if __name__ == '__main__':
    parser=argparse.ArgumentParser(); sub=parser.add_subparsers(dest='command',required=True)
    create=sub.add_parser('seal'); create.add_argument('run',type=Path)
    create.add_argument('--assessment',type=Path,required=True); create.add_argument('--sha256',required=True)
    check=sub.add_parser('verify'); check.add_argument('directory',type=Path); check.add_argument('--sha256',required=True)
    args=parser.parse_args()
    if args.command == 'seal': seal(args.run,args.assessment,args.sha256)
    else: verify(args.directory,args.sha256)
