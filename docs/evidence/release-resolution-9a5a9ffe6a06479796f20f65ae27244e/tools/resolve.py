"""Inspect newly available local evidence and the current Paper dependency graph."""
import argparse
from datetime import datetime
import json
import os
from pathlib import Path
import re
import sys
import tarfile
import zipfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/release-dependencies'))
import capacity as c
import provenance as p

BASE = ROOT / 'docs/evidence/release-dependencies-163339c0d53f4f51be4328438e095797'
PIN = 'a861188f52743eb71c20875394f6ab5c570b40dcfdfebd6043dc64270c67fa20'
ASSESS = ROOT / 'docs/evidence/ai-only-assessment-efb5f9edfd7746ce98d03d20fefb5c39/assessment.json'
ASSESS_PIN = '869c501ddc936c030728b9cb18efc4254e027f4f424de95cd65ecf1f28e96fe4'
PRIVATE = ('paper-four-families-dimensions-and-topology', 'paper-cuts-folds-labels-and-instructions',
           'paper-sheet-fit-and-estimates', 'paper-pdf-and-svg-zip', 'paper-save-and-canonical-identity',
           'paper-persistence-and-security')
EXTERNAL = ('resource-policy-comparison', 'cursor-target', 'security-target')


def incremental(root, since, expected):
    matches, errors, skipped = [], [], []
    count = archives = 0
    cutoff = c.stamp(since).timestamp()
    for directory, dirs, files in os.walk(root, followlinks=False):
        dirs[:] = sorted(d for d in dirs if d not in p.SKIP and not (Path(directory)/d).is_symlink()
                         and not d.startswith('release-resolution-'))
        for name in sorted(files):
            path = Path(directory) / name
            rel = path.relative_to(root).as_posix()
            if path.is_symlink() or name.startswith('.env') or name.lower().endswith(('.key', '.pem', '.p12', '.pfx')):
                continue
            try:
                stat = path.stat()
                if max(stat.st_mtime, getattr(stat, 'st_birthtime', stat.st_ctime)) <= cutoff:
                    continue
                count += 1
                if p.file_hash(path) == expected:
                    matches.append(rel)
                if not name.lower().endswith(p.ARCHIVES):
                    continue
                archives += 1
                if zipfile.is_zipfile(path):
                    with zipfile.ZipFile(path) as archive:
                        for item in archive.infolist():
                            if item.is_dir():
                                continue
                            if item.file_size > p.MEMBER_LIMIT:
                                skipped.append(rel + '!' + item.filename)
                            else:
                                with archive.open(item) as stream:
                                    if p.stream_hash(stream) == expected:
                                        matches.append(rel + '!' + item.filename)
                else:
                    with tarfile.open(path) as archive:
                        for item in archive:
                            if not item.isfile():
                                continue
                            if item.size > p.MEMBER_LIMIT:
                                skipped.append(rel + '!' + item.name)
                            else:
                                with archive.extractfile(item) as stream:
                                    if p.stream_hash(stream) == expected:
                                        matches.append(rel + '!' + item.name)
            except (OSError, ValueError, tarfile.TarError, zipfile.BadZipFile, RuntimeError) as error:
                errors.append(dict(path=rel, error=type(error).__name__))
    return dict(files=count, archives=archives, matches=matches, errors=errors, skipped=skipped,
                limitation='Incremental by filesystem creation or modification time. Preserved timestamps can hide new files.')


def inspect():
    if c.digest(BASE/'manifest.json') != PIN:
        raise ValueError('Baseline pin mismatch')
    manifest = c.read(BASE/'manifest.json')
    if c.digest(ASSESS.parent/'manifest.json') != ASSESS_PIN:
        raise ValueError('Assessment manifest pin mismatch')
    assessment_manifest = c.read(ASSESS.parent/'manifest.json')
    entry = next(r for r in assessment_manifest['artifacts'] if r['path'] == 'assessment.json')
    if c.digest(ASSESS) != entry['sha256']:
        raise ValueError('Assessment artifact changed')
    assessment = c.read(ASSESS)
    if assessment['sourceIdentity'] != c.source_identity() or manifest['sourceIdentity'] != c.source_identity():
        raise ValueError('Source identity changed')
    gates = {g['id']: g for g in assessment['gates']}
    registry = {g['id']: g for g in c.read(ROOT/'ops/readiness/requirements.json')['gates']}
    original = c.read(ROOT/p.ORIGINAL)
    expected = original['inspectedSourceSha256'][p.SOURCE]
    short = registry['paper-history']['historicalSha256']
    difference = next(r for r in c.read(ROOT/'docs/evidence/acceptance-gates-20261219/paper-source-differences.json')
                      if r['path'] == p.SOURCE)
    if difference['historicalSha256'] != expected:
        raise ValueError('Historical difference mismatch')
    legacy = c.read(ROOT/'docs/evidence/external-closure-0e1da9ecdcda453ca6b740c22caaee02/git-object-search.json')
    sys.path.insert(0, str(ROOT/'ops/external-intake'))
    import closure_watch as watch
    discovery = dict(submissions=watch.discover(), accessibility=watch.discover(ROOT, watch.ACCESS_INBOXES),
                     local=watch.discover_local_records())
    def gate(name):
        return dict(id=name, status=gates[name]['after'], dependencies=registry[name].get('dependsOn', []),
                    checks=gates[name]['checks'], reason=gates[name]['reason'])
    return dict(baselineManifestSha256=PIN, sourceIdentity=c.source_identity(),
        automationIdentity=manifest['automationIdentity'], discovery=discovery,
        paper=dict(private=[gate(g) for g in PRIVATE], environment=[gate(g) for g in EXTERNAL],
                   readiness=gate('paper-owner'), activation=gate('paper-activation'),
                   history=gate('paper-history'), historyIsReadinessDependency=(
                       'paper-history' in set(registry['paper-owner'].get('dependsOn', [])) | set(EXTERNAL))),
        provenance=dict(originalSha256=expected, registrySha256=short,
            originalManifestSha256=c.digest(ROOT/p.ORIGINAL), differenceMatches=expected == difference['historicalSha256'],
            evidenceLinks=p.evidence_links(ROOT, original), priorObjectSearchExpected=legacy['expectedSha256'],
            priorObjectSearchUsedOriginal=legacy['expectedSha256'] == expected,
            incremental=incremental(ROOT, manifest['createdUtc'], expected)),
        decisions=[gate(g) for g in ('od07-owner', 'resource-target', 'release', 'shared-assistance',
                   'shared-assistance-implementation', 'shared-workflow', 'shared-workflow-implementation', 'paper-runtime')],
        targetOperations=0, approvalsAccepted=0, gateTransitions=[])


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    result = inspect()
    if args.output:
        c.write(args.output, result)
    else:
        print(json.dumps(result, indent=2))
