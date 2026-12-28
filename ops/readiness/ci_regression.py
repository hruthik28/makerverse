"""Validate source-bound disposable CI regression receipts. No target access."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

from evaluate import ROOT, load, sha, source_identity, timestamp

STAGES = (
    'migrations and schema privileges', 'PostgreSQL backend tests',
    'PaperProjectHttpPostgresIntegrationTest', 'CursorProjectListingPostgresIntegrationTest',
    'disposable backup and restore', 'disposable recovery cluster',
    'cross-cluster backup and restore', 'packaged application readiness',
    'packaged browser smoke', 'disposable browser application',
    'disposable authenticated browser suite', 'disposable cleanup',
)
SPECS = (
    'accessibility.spec.ts', 'auth-flow.spec.ts', 'auth-pacing.spec.ts',
    'book-calculation.spec.ts', 'brick-calculation.spec.ts', 'prototype.spec.ts',
    'qa-accessibility-closure.spec.ts', 'visual-matrix.spec.ts',
)
V3_SPECS = ('shared-project.spec.ts', 'paper-calculation.spec.ts')


def required_specs(root=ROOT):
    registry = load(root / 'ops/readiness/requirements.json')
    return SPECS + V3_SPECS if registry.get('schemaVersion') == 3 else SPECS
TOOLS = ('.github/workflows/ci.yml', 'ops/ci/verify-database.py',
         'ops/readiness/ci_regression.py', 'ops/readiness/evaluate.py',
         'ops/readiness/requirements.json')


def git(root, *args, input=None):
    return subprocess.check_output(['git', *args], cwd=root, input=input)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def committed_identities(root, commit):
    if not re.fullmatch(r'[0-9a-f]{40}', commit):
        raise ValueError('Full commit SHA required')
    if git(root, 'rev-parse', '--verify', commit + '^{commit}').decode().strip() != commit:
        raise ValueError('Commit unavailable')
    entries = {}
    for entry in git(root, 'ls-tree', '-rz', '--full-tree', commit).split(b'\0'):
        if entry:
            meta, path = entry.split(b'\t', 1)
            mode, kind, oid = meta.decode().split()
            if kind == 'blob':
                entries[path.decode()] = oid
    files = [p for p in entries if p.startswith(('backend/src/', 'frontend/src/', 'frontend/tests/'))]
    files += [p for p in ('backend/pom.xml', 'frontend/package.json', 'frontend/package-lock.json',
              'frontend/vite.config.ts', 'frontend/playwright.config.ts', 'frontend/tsconfig.json',
              'frontend/tsconfig.app.json', 'frontend/tsconfig.node.json', 'compose.yaml') if p in entries]
    selected = sorted(set(files) | set(TOOLS))
    if not files or any(p not in entries for p in TOOLS):
        raise ValueError('Incomplete committed source or tooling')
    oids = sorted({entries[p] for p in selected})
    data = git(root, 'cat-file', '--batch', input=('\n'.join(oids) + '\n').encode())
    blobs = {}
    pos = 0
    for oid in oids:
        end = data.index(b'\n', pos)
        actual, kind, size = data[pos:end].decode().split()
        if actual != oid or kind != 'blob':
            raise ValueError('Invalid Git object')
        pos = end + 1
        blobs[oid] = data[pos:pos + int(size)]
        pos += int(size) + 1
    lines = [p + ' ' + digest(blobs[entries[p]]).upper() for p in sorted(files)]
    identity = 'source-set-sha256:' + digest(('\n'.join(lines) + '\n').encode())
    tool_lines = [p + ' ' + digest(blobs[entries[p]].replace(b'\r\n', b'\n')) for p in TOOLS]
    return identity, digest(('\n'.join(tool_lines) + '\n').encode())


def working_tool_identity(root):
    lines = [p + ' ' + digest((root / p).read_bytes().replace(b'\r\n', b'\n')) for p in TOOLS]
    return digest(('\n'.join(lines) + '\n').encode())


def browser_cases(report, discovery=False):
    cases = {}

    def walk(suite):
        for spec in suite.get('specs', []):
            file = spec['file'].replace('\\', '/').split('/')[-1]
            if file not in SPECS + V3_SPECS:
                raise ValueError('Unexpected browser spec')
            for test in spec['tests']:
                key = file + ':' + spec['id'] + ':' + (test.get('projectName') or 'default')
                if key in cases or test.get('expectedStatus') != 'passed':
                    raise ValueError('Duplicate or non-passing browser expectation')
                if not discovery:
                    results = test['results']
                    if (test.get('status') != 'expected' or len(results) != 1 or
                            results[0]['status'] != 'passed' or results[0].get('retry') != 0):
                        raise ValueError('Browser test skipped, retried or failed')
                cases[key] = file
        for child in suite.get('suites', []):
            walk(child)

    if report.get('errors'):
        raise ValueError('Browser reporter errors')
    for suite in report['suites']:
        walk(suite)
    if set(cases.values()) != set(required_specs()) or len(cases) < 20:
        raise ValueError('Incomplete browser inventory')
    return sorted(cases)


def validate(root, receipt, identity, gate=None):
    if receipt.get('schemaVersion') != 1 or receipt.get('repository') != 'hruthik28/makerverse':
        raise ValueError('Unsupported CI receipt')
    if not re.fullmatch(r'[1-9][0-9]*', receipt.get('runId', '')):
        raise ValueError('CI run ID required')
    committed, tools = committed_identities(root, receipt['sourceCommit'])
    if (committed != identity or receipt['sourceIdentity'] != identity or
            receipt['sourceIdentityAfterRun'] != identity or receipt['toolIdentity'] != tools or
            working_tool_identity(root) != tools):
        raise ValueError('CI source or tooling identity mismatch')
    if timestamp(receipt['startUtc']) > timestamp(receipt['endUtc']):
        raise ValueError('Invalid CI interval')
    if receipt.get('exitCode') != 0 or receipt.get('cleanupVerified') is not True:
        raise ValueError('Incomplete CI regression or cleanup')
    if receipt.get('stages') != list(STAGES):
        raise ValueError('Incomplete CI stage inventory')
    groups = receipt['backend']
    if set(groups) != {'ordinary', 'PaperProjectHttpPostgresIntegrationTest',
                       'CursorProjectListingPostgresIntegrationTest'}:
        raise ValueError('Incomplete backend groups')
    counts = {}
    for group in groups.values():
        if not group:
            raise ValueError('Empty backend group')
        for name, count in group.items():
            if not re.fullmatch(r'[A-Za-z0-9_.$]+Test(?:\$[A-Za-z0-9_$]+)?', name) or type(count) is not int or count < 1 or name in counts:
                raise ValueError('Invalid or duplicate backend test')
            counts[name] = count
    if sum(counts.values()) < 298:
        raise ValueError('Incomplete backend regression')
    if required_specs(root) != SPECS:
        classes = {name.split('.')[-1] for name in counts}
        if not {'ProjectCollaborationPostgresIntegrationTest', 'ProjectCollaborationTransitionTest',
                'PaperCalculationServiceTest', 'PaperMultiCopyExportTest'} <= classes:
            raise ValueError('Included capability backend acceptance missing')
    for name in ('PaperProjectHttpPostgresIntegrationTest', 'CursorProjectListingPostgresIntegrationTest'):
        if not any(key.split('.')[-1] == name for key in groups[name]):
            raise ValueError('Missing isolated backend suite')
    expected, actual = receipt['browser']['discovered'], receipt['browser']['passed']
    if (not isinstance(expected, list) or expected != sorted(set(expected)) or actual != expected or
            len(expected) < 20 or any(not re.fullmatch(r'[a-z0-9.-]+\.spec\.ts:[a-f0-9]{20}-[a-f0-9]{20}:(?:chromium|default)', x) for x in expected) or
            {x.split(':')[0] for x in expected} != set(required_specs(root))):
        raise ValueError('Incomplete or inconsistent browser inventory')
    if gate:
        if gate['kind'] != 'local' or gate.get('implemented') is False or gate.get('offlineValidation'):
            raise ValueError('CI receipt cannot establish this gate')
        classes = {name.split('.')[-1] for name in counts}
        if not set(gate.get('tests', [])) <= classes:
            raise ValueError('Required backend tests missing')
        if not set(gate.get('browserTests', [])) <= set(required_specs(root)):
            raise ValueError('Required browser tests missing')
    return True


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('receipt', type=Path)
    args = parser.parse_args()
    validate(ROOT, load(args.receipt), source_identity())
    print('Current-source CI receipt verified')


if __name__ == '__main__':
    main()
