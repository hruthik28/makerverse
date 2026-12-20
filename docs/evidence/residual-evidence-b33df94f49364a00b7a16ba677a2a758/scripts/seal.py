"""Seal a new residual campaign without modifying any previous evidence package."""
import argparse
import datetime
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


def sha(path): return hashlib.sha256(path.read_bytes()).hexdigest()
def load(path): return json.loads(path.read_text(encoding='utf-8-sig'))
def evidence(path):
    p=Path(path).resolve()
    if not p.is_relative_to((ROOT/'docs/evidence').resolve()): raise ValueError('Evidence path outside workspace')
    return p


def verify(directory,pin):
    directory=evidence(directory); manifest=directory/'manifest.json'
    if sha(manifest)!=pin: raise ValueError('Manifest pin mismatch')
    data=load(manifest); rows=data['artifacts']; names={r['path'] for r in rows}
    actual={p.relative_to(directory).as_posix() for p in directory.rglob('*') if p.is_file()}
    if len(names)!=len(rows) or actual!=names|{'manifest.json'}: raise ValueError('Artifact inventory mismatch')
    for r in rows:
        raw=directory/r['path']; p=raw.resolve()
        if raw.is_symlink() or not p.is_relative_to(directory) or p.stat().st_size!=r['bytes'] or sha(p)!=r['sha256']:
            raise ValueError('Artifact mismatch: '+r['path'])
    if data['sourceIdentity']!=source_identity() or data['automationIdentity']!=automation_identity():
        raise ValueError('Current source or automation identity differs')
    for name,digest in data['buildFiles'].items():
        if sha(ROOT/name)!=digest: raise ValueError('Build file differs: '+name)
    for key in ('canonical','assessment'):
        p=evidence(ROOT/data[key]['path'])
        if sha(p)!=data[key]['sha256']: raise ValueError(key+' pin mismatch')
        if key=='canonical': verify_canonical(p)
        else:
            import importlib.util
            spec=importlib.util.spec_from_file_location('residual_assess',ROOT/'ops/ai-only/assess.py')
            module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
            module.verify(p.parent,data[key]['sha256'])
    return dict(verified=True,artifacts=len(rows),sourceIdentity=data['sourceIdentity'],automationIdentity=data['automationIdentity'])


def seal(inputs,canonical,canonical_pin,assessment,assessment_pin):
    canonical,assessment=evidence(canonical),evidence(assessment)
    if sha(canonical)!=canonical_pin or sha(assessment)!=assessment_pin: raise ValueError('Input pin mismatch')
    verify_canonical(canonical)
    previous=load(ROOT/'docs/evidence/ai-only-assessment-59cdf223364d4eefafe60150aae442f1/assessment.json')
    current=load(assessment.parent/'assessment.json')
    prior={g['id']:g['after'] for g in previous['gates']}
    transitions=[dict(id=g['id'],before=prior[g['id']],after=g['after']) for g in current['gates'] if prior[g['id']]!=g['after']]
    out=ROOT/'docs/evidence'/('residual-evidence-'+uuid.uuid4().hex);out.mkdir()
    def copy(src,dest):
        target=out/dest;target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(src,target)
    for item in inputs:
        p=evidence(item)
        if p.is_dir():
            for f in sorted(p.rglob('*')):
                if f.is_file(): copy(f,Path('raw')/p.name/f.relative_to(p))
        else: copy(p,Path('raw')/p.name)
    for p in (ROOT/'ops/residual-verification').glob('*.py'): copy(p,Path('scripts')/p.name)
    for name in ('backend/pom.xml','backend/Dockerfile','backend/src/main/java/com/makerverse/platform/brick/BrickRevisionExportService.java',
                 'backend/src/test/java/com/makerverse/platform/brick/BrickRevisionExportServiceTest.java',
                 'frontend/src/studios/brick/BrickPreview.tsx','frontend/src/studios/brick/brickScene.ts',
                 'frontend/unit-tests/brickScene.test.ts','ops/engineering-hardening/scene.py','ops/engineering-hardening/scene.cjs'):
        copy(ROOT/name,Path('source')/name)
    artifacts=[dict(path=p.relative_to(out).as_posix(),bytes=p.stat().st_size,sha256=sha(p))
               for p in sorted(out.rglob('*')) if p.is_file()]
    record=dict(schemaVersion=1,scope='local-residual-verification',createdAt=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                sourceIdentity=source_identity(),automationIdentity=automation_identity(),
                buildFiles={n:sha(ROOT/n) for n in ('backend/Dockerfile','backend/.dockerignore','backend/pom.xml','frontend/.dockerignore','frontend/unit-tests/brickScene.test.ts')},
                canonical=dict(path=canonical.relative_to(ROOT).as_posix(),sha256=canonical_pin),
                assessment=dict(path=assessment.relative_to(ROOT).as_posix(),sha256=assessment_pin),
                artifacts=artifacts,gateTransitions=transitions)
    (out/'manifest.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf-8')
    return dict(directory=str(out),sha256=sha(out/'manifest.json'))


def main():
    p=argparse.ArgumentParser();sub=p.add_subparsers(dest='command',required=True)
    s=sub.add_parser('seal');s.add_argument('--input',action='append',required=True)
    for key in ('canonical','canonical-sha256','assessment','assessment-sha256'): s.add_argument('--'+key,required=True)
    v=sub.add_parser('verify');v.add_argument('directory');v.add_argument('--sha256',required=True)
    a=p.parse_args()
    result=seal(a.input,a.canonical,a.canonical_sha256,a.assessment,a.assessment_sha256) if a.command=='seal' else verify(a.directory,a.sha256)
    print(json.dumps(result,indent=2))


if __name__=='__main__': main()
