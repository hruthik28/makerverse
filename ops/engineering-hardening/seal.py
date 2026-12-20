"""Seal and independently verify the current local engineering campaign."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import shutil
import sys
import uuid

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'ops/readiness'))
from evaluate import source_identity
from automation_identity import automation_identity
from verify_evidence import verify as verify_canonical

def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def load(p): return json.loads(p.read_text(encoding='utf-8-sig'))
def local(path):
    p=Path(path).resolve()
    if not p.is_relative_to((ROOT/'docs/evidence').resolve()): raise ValueError('Evidence path outside repository')
    return p
def verify(directory,pin):
    directory=local(directory); manifest=directory/'manifest.json'
    if sha(manifest)!=pin: raise ValueError('Manifest pin mismatch')
    data=load(manifest); rows=data['artifacts']
    names=[r['path'] for r in rows]
    if len(set(names))!=len(names): raise ValueError('Duplicate artifact')
    actual={p.relative_to(directory).as_posix() for p in directory.rglob('*') if p.is_file()}
    if actual!=set(names)|{'manifest.json'}: raise ValueError('Inventory mismatch')
    for row in rows:
        raw=directory/row['path']; p=raw.resolve()
        if raw.is_symlink() or not p.is_relative_to(directory) or p.stat().st_size!=row['bytes'] or sha(p)!=row['sha256']:
            raise ValueError('Artifact mismatch: '+row['path'])
    if data['sourceIdentity']!=source_identity() or data['automationIdentity']!=automation_identity():
        raise ValueError('Current source or automation differs')
    for name,digest in data['buildFiles'].items():
        if sha(ROOT/name)!=digest: raise ValueError('Build definition differs: '+name)
    canonical=local(data['canonical']['path'])
    if sha(canonical)!=data['canonical']['sha256']: raise ValueError('Canonical pin mismatch')
    verify_canonical(canonical)
    assessment=local(data['assessment']['path'])
    if sha(assessment)!=data['assessment']['sha256']: raise ValueError('Assessment pin mismatch')
    from importlib.util import spec_from_file_location, module_from_spec
    spec=spec_from_file_location('assess',ROOT/'ops/ai-only/assess.py')
    mod=module_from_spec(spec);spec.loader.exec_module(mod)
    mod.verify(assessment.parent,data['assessment']['sha256'])
    return dict(verified=True,artifacts=len(rows),sourceIdentity=data['sourceIdentity'])

def seal(probe,images,canonical,pin,assessment,assessment_pin):
    probe,images,canonical,assessment=map(local,(probe,images,canonical,assessment))
    if sha(canonical)!=pin or sha(assessment)!=assessment_pin: raise ValueError('Input manifest pin mismatch')
    verify_canonical(canonical)
    out=ROOT/'docs/evidence'/('engineering-evidence-'+uuid.uuid4().hex);out.mkdir()
    def copy(src,dest):
        dest=out/dest;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(src,dest)
    for phase in ('before','after'):
        name=f'engineering-scene-{phase}-20261219.json'
        copy(ROOT/'docs/evidence'/name,name)
    for name in ('engineering-scene-after-disposal-20261219.json','engineering-final-triage-v2-20261219.json',
                 'engineering-frontend-unit-20261219.log','engineering-build-context-20261219.log',
                 'engineering-focused-compare-20261219.log'):
        copy(ROOT/'docs/evidence'/name,name)
    for name in ('engineering-scout-runtime-20261219','engineering-scout-build-20261219',
                 'engineering-scout-donor-20261219','engineering-scout-jammy-jre-20261219',
                 'engineering-scout-jammy-jdk-20261219'):
        for p in (ROOT/'docs/evidence'/name).iterdir():
            if p.is_file(): copy(p,'baseline-scans/'+name+'/'+p.name)
    for name in ('database.json','exports.json','runner.log'):
        copy(probe/name,'probe/'+name)
    for p in images.rglob('*'):
        if p.is_file(): copy(p,'images/'+p.relative_to(images).as_posix())
    for p in (ROOT/'ops/engineering-hardening').iterdir():
        if p.is_file() and p.suffix in ('.py','.cjs','.tsx'): copy(p,'scripts/'+p.name)
    for name in ('backend/Dockerfile','frontend/.dockerignore','frontend/src/studios/brick/BrickPreview.tsx',
                 'frontend/src/studios/brick/brickScene.ts','frontend/unit-tests/brickScene.test.ts',
                 'backend/src/test/java/com/makerverse/platform/brick/BrickRevisionExportServiceTest.java'):
        copy(ROOT/name,'source/'+name)
    files=[dict(path=p.relative_to(out).as_posix(),bytes=p.stat().st_size,sha256=sha(p))
           for p in sorted(out.rglob('*')) if p.is_file()]
    record=dict(schemaVersion=1,scope='local-engineering-hardening',createdAt=dt.datetime.now(dt.timezone.utc).isoformat(),
      sourceIdentity=source_identity(),automationIdentity=automation_identity(),
      buildFiles={n:sha(ROOT/n) for n in ('backend/Dockerfile','frontend/.dockerignore')},
      canonical=dict(path=canonical.relative_to(ROOT).as_posix(),sha256=pin),
      assessment=dict(path=assessment.relative_to(ROOT).as_posix(),sha256=assessment_pin),
      artifacts=files,gateTransitions=[])
    (out/'manifest.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
    return dict(directory=str(out),sha256=sha(out/'manifest.json'))

if __name__=='__main__':
    p=argparse.ArgumentParser();sub=p.add_subparsers(dest='command',required=True)
    s=sub.add_parser('seal')
    for k in ('probe','images','canonical','pin','assessment','assessment-pin'): s.add_argument('--'+k,required=True)
    v=sub.add_parser('verify');v.add_argument('directory');v.add_argument('--sha256',required=True)
    a=p.parse_args()
    result=seal(a.probe,a.images,a.canonical,a.pin,a.assessment,a.assessment_pin) if a.command=='seal' else verify(a.directory,a.sha256)
    print(json.dumps(result,indent=2))
