"""Local deployment preflight and operational evidence validation. No deployment actions."""
import argparse
import ipaddress
import json
from pathlib import Path
import re
import shutil
import sys

from evaluate import ROOT, load, safe, sha, source_identity

SECRET_NAMES = {'MAKERVERSE_DB_ADMIN_PASSWORD', 'MAKERVERSE_DATABASE_PASSWORD',
                'MAKERVERSE_MIGRATION_DATABASE_PASSWORD', 'MAKERVERSE_RATE_LIMIT_HMAC_KEY'}


def configuration(config):
    if set(config) != {'schemaVersion', 'scope', 'secretReferences', 'proxyCidrs', 'clock', 'paperRuntime'}:
        raise ValueError('Unexpected configuration fields')
    if config['schemaVersion'] != 1 or config['scope'] != 'local-disposable':
        raise ValueError('Only disposable local configuration is supported')
    if set(config['secretReferences']) != SECRET_NAMES or len(config['secretReferences']) != len(SECRET_NAMES):
        raise ValueError('Required secret references missing or duplicated')
    for cidr in config['proxyCidrs']:
        if ipaddress.ip_network(cidr, strict=True).prefixlen == 0:
            raise ValueError('Universal proxy trust forbidden')
    if config['clock'] != 'fenced' or config['paperRuntime'] is not False:
        raise ValueError('Clock and Paper gates must remain fenced')


def migrations(root, catalog):
    folder = root / 'backend/src/main/resources/db/migration'
    files = list(folder.glob('V*__*.sql'))
    versions = {}
    for file in files:
        match = re.fullmatch(r'V([1-9][0-9]*)__.+\.sql', file.name)
        if not match or int(match[1]) in versions:
            raise ValueError('Invalid or duplicate migration')
        versions[int(match[1])] = file
    if sorted(versions) != list(range(1, len(catalog) + 1)):
        raise ValueError('Migration ordering or count mismatch')
    irreversible = []
    for version, file in sorted(versions.items()):
        entry = catalog[version-1]
        if entry != dict(file=file.name, sha256=sha(file)):
            raise ValueError('Migration differs from reviewed catalog: ' + file.name)
        if re.search(r'\b(?:DROP|TRUNCATE|DELETE)\b', file.read_text(encoding='utf-8-sig'), re.I):
            irreversible.append(file.name)
    return irreversible


def playwright_summary(text):
    # The list reporter prints one numbered result per test and a final summary.
    text = re.sub(r'\x1b\[[0-9;]*m', '', text)
    summaries = [line.strip() for line in text.splitlines()
                 if re.match(r'^\s*\d+\s+(?:passed|failed|skipped|interrupted|flaky|did not run)\b', line)]
    if len(summaries) != 1:
        raise ValueError('Missing or ambiguous Playwright summary')
    match = re.fullmatch(r'([1-9]\d*) passed \((?:\d+(?:\.\d+)?(?:ms|s|m|h)(?:\s+\d+(?:\.\d+)?(?:ms|s|m|h))*)\)', summaries[0])
    if not match:
        raise ValueError('Playwright did not finish successfully')
    count = int(match[1])
    results = re.findall(r'^\s*(ok|not ok|[-x])\s+(\d+)\s+tests[\\/]', text, re.M)
    if len(results) != count or any(status != 'ok' for status, _ in results) or sorted(int(n) for _, n in results) != list(range(1, count + 1)):
        raise ValueError('Incomplete or inconsistent Playwright test results')
    return count


def validation_migration_counts(text, expected):
    counts = re.findall(r'Successfully validated (\d+) migrations\b', text)
    if not counts or any(int(count) != expected for count in counts):
        raise ValueError('Migration validation count differs from reviewed catalog')


def operational_log(root, run_path, log_path, require_failure_probes=False):
    run = load(run_path)
    if run.get('exitCode') != 0 or run.get('logSha256', '').lower() != sha(log_path):
        raise ValueError('Failed or changed operational run')
    identity = source_identity(root)
    if run.get('sourceIdentityBeforeRun') != identity or run.get('sourceIdentityAfterRun') != identity:
        raise ValueError('Operational source identity mismatch')
    text = log_path.read_text(encoding='utf-8-sig')
    lines = [line.removeprefix('OperationalProbe ') for line in text.splitlines() if line.startswith('OperationalProbe ')]
    if len(lines) != 1:
        raise ValueError('Missing or duplicate live operational probe')
    probe = json.loads(lines[0])
    if require_failure_probes and (probe.get('probeVersion') != 3 or
                                   probe.get('connectionLimitRejected') is not True or
                                   probe.get('slowQueryTimedOut') is not True or
                                   type(probe.get('applicationPoolBlockedConnections')) is not int or
                                   probe['applicationPoolBlockedConnections'] < 10 or
                                   not 500 <= probe.get('readyUnderPoolExhaustion', 0) <= 599 or
                                   probe.get('readyAfterPoolRecovery') != 200 or
                                   probe.get('memoryPressureAllocatedBytes') != 16777216 or
                                   any(type(probe.get(k)) is not int or probe[k] <= 0 for k in
                                       ('memoryCurrentBeforeBytes', 'memoryCurrentDuringBytes')) or
                                   probe.get('readyUnderMemoryPressure') != 200 or
                                   probe.get('readyAfterMemoryPressure') != 200):
        raise ValueError('Live connection, slow-query, application pool and bounded memory probes required')
    if any(probe.get(k) != 200 for k in ('liveness','readiness','database','liveWithoutDatabase','readyAfterRestart')) or not 500 <= probe.get('readyWithoutDatabase', 0) <= 599:
        raise ValueError('Operational health result mismatch')
    catalog = load(root / 'ops/readiness/migrations.json')
    migrations(root, catalog)
    validation_migration_counts(text, len(catalog))
    for pattern in ('Disposable backup failure-path tests passed',
                    'Disposable cross-cluster failure-path tests passed', 'Volume makerverse-e2e-'):
        if pattern not in text:
            raise ValueError('Missing operational evidence: ' + pattern)
    playwright_summary(text)
    return probe


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--run-record', type=Path); p.add_argument('--log', type=Path)
    args = p.parse_args()
    try:
        config = load(ROOT / 'ops/readiness/local-config.json')
        configuration(config)
        irreversible = migrations(ROOT, load(ROOT / 'ops/readiness/migrations.json'))
        result = dict(scope='local-disposable', configuration='PASS', migrationCatalog='PASS',
                      possibleIrreversibleMigrations=irreversible, freeDiskBytes=shutil.disk_usage(ROOT).free,
                      secretValuesRead=False, targetVerified=False, rollback='Review destructive operations; restore tested separately')
        if bool(args.run_record) != bool(args.log):
            raise ValueError('Run record and log required together')
        if args.run_record:
            result['liveProbes'] = operational_log(ROOT, args.run_record, args.log)
            result['liveVerification'] = 'PASS_LOCAL'
        else:
            result['liveVerification'] = 'IMPLEMENTED_UNVERIFIED'
        print(json.dumps(result, indent=2))
        return 0
    except (ValueError, KeyError, TypeError, OSError) as error:
        print(json.dumps(dict(status='FAILED', reason=str(error))), file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
