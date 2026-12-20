"""Local V1 follow-up register. Records communications without sending them."""
import argparse
import copy
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys

from inspect_submission import ROOT, digest, read_json, timestamp

TRACKER = ROOT / 'docs/closure/v1-owner-followup-tracker.json'
EVENTS = ROOT / 'docs/closure/v1-owner-followup-events.jsonl'
TRACKER_PIN = '736415ef9367c282f2f2aa52091b816da9af2bda265e45f59ac8bbea369d0248'
HEX = re.compile(r'[0-9a-f]{64}')


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(',', ':'), ensure_ascii=False, allow_nan=False).encode()


def fingerprint(value):
    return hashlib.sha256(canonical(value)).hexdigest()


def date(value):
    if not isinstance(value, str) or not re.fullmatch(r'\d{4}-\d{2}-\d{2}', value):
        raise ValueError('Use an ISO calendar date')
    return dt.date.fromisoformat(value)


def business_date(start, days, holidays):
    if type(days) is not int or not 0 <= days <= 366:
        raise ValueError('Invalid business-day interval')
    current = date(start)
    excluded = {date(h) for h in holidays}
    while days:
        current += dt.timedelta(days=1)
        if current.weekday() < 5 and current not in excluded:
            days -= 1
    return current.isoformat()


def schedule_config(config):
    if set(config) != {'firstBusinessDays', 'secondBusinessDays', 'escalationBusinessDays', 'holidays'}:
        raise ValueError('Invalid schedule fields')
    values = [config[k] for k in ('firstBusinessDays', 'secondBusinessDays', 'escalationBusinessDays')]
    if any(type(v) is not int for v in values) or not 0 < values[0] < values[1] < values[2] <= 366:
        raise ValueError('Schedule intervals must increase')
    if not isinstance(config['holidays'], list) or len(set(config['holidays'])) != len(config['holidays']):
        raise ValueError('Invalid holiday list')
    for holiday in config['holidays']:
        date(holiday)
    return config


def load_tracker(path=TRACKER):
    tracker = read_json(path)
    if fingerprint(tracker) != TRACKER_PIN:
        raise ValueError('Baseline tracker changed')
    ids = [r['id'] for r in tracker['requests']]
    original = read_json(ROOT / 'docs/closure/v1-closure-watch-register.json')
    if len(ids) != 18 or len(set(ids)) != 18 or set(ids) != {r['gate'] for r in original['requests']}:
        raise ValueError('Request inventory mismatch')
    schedule_config(tracker['schedule'])
    from current_baseline import resolve
    _, _, tracker['activeSourceIdentity'] = resolve()
    return tracker


def require_text(payload, *fields):
    if any(not isinstance(payload.get(k), str) or not payload[k].strip() for k in fields):
        raise ValueError('Required reference or text missing: ' + ', '.join(fields))


def safe_local(name):
    if not isinstance(name, str) or Path(name).is_absolute() or '..' in Path(name).parts or '\\' in name:
        raise ValueError('Repository-relative path required')
    path = ROOT / name
    if path.resolve() != path or not path.is_relative_to(ROOT) or not path.exists():
        raise ValueError('Local path missing or outside workspace')
    return path


def verify_submission(tracker, row, payload):
    from verify_watch import verify
    from evaluate import trusted_records, registry_identity
    from closure_watch import attestation_for
    require_text(payload, 'watch', 'watchSha256', 'manifestSha256')
    if not HEX.fullmatch(payload['watchSha256']) or not HEX.fullmatch(payload['manifestSha256']):
        raise ValueError('Invalid evidence pin')
    registered = next((s for s in row['submissions'] if s['manifestSha256'] == payload['manifestSha256']), None)
    if not registered:
        raise ValueError('Register the submission first')
    watch = safe_local(payload['watch'])
    verify(watch, payload['watchSha256'], ROOT)
    report = read_json(watch / 'report.json')
    if report['sourceIdentity'] != tracker.get('activeSourceIdentity', tracker['sourceIdentity']):
        raise ValueError('Watch source mismatch')
    bundle = safe_local(registered['bundle'])
    if digest(bundle / 'manifest.json') != payload['manifestSha256']:
        raise ValueError('Original submission changed')
    candidates = [s for s in report['submissions'] if s['bundle'] == registered['bundle']
                  and s.get('manifestSha256', payload['manifestSha256']) == payload['manifestSha256']
                  and s.get('gate') in (None, row['id'])]
    if len(candidates) != 1:
        raise ValueError('Watch does not identify the registered submission')
    entry = candidates[0]
    state = entry['state']
    authority_references = []
    try:
        envelope = read_json(bundle / 'manifest.json')
    except (ValueError, UnicodeError):
        envelope = {}
    if not isinstance(envelope, dict):
        envelope = {}
    gate = next(g for g in report['gates'] if g['id'] == row['id'])
    if state == 'AUTHENTICATED':
        require_text(payload, 'trustPolicy', 'trustSha256')
        trusted = trusted_records(ROOT, safe_local(payload['trustPolicy']), payload['trustSha256'])
        bundle = safe_local(registered['bundle'])
        envelope = read_json(bundle / 'manifest.json')
        if digest(bundle / 'manifest.json') != payload['manifestSha256']:
            raise ValueError('Original submission changed')
        roles = {a['role']: bundle / a['path'] for a in envelope['artifacts']}
        registry_sha = registry_identity(read_json(ROOT / 'ops/readiness/requirements.json'))
        if row['kind'] == 'resource-policy':
            records = [attestation_for(roles[k], trusted, allow_copy=True)
                       for k in ('target-attestation', 'limit-attestation')]
            if {r['gate'] for r in records} != {'resource-target', 'od07-owner'}:
                raise ValueError('Resource authority scope mismatch')
        else:
            records = [attestation_for(roles['signed-attestation'], trusted)]
            if records[0]['gate'] != row['id'] or records[0]['kind'] != row['kind']:
                raise ValueError('Authority scope mismatch')
        if any(r['sourceIdentity'] != tracker.get('activeSourceIdentity', tracker['sourceIdentity']) or r['registrySha256'] != registry_sha for r in records):
            raise ValueError('Authority source or registry mismatch')
        authority_references = [r['authorityReference'] for r in records]
        now = dt.datetime.now(dt.timezone.utc)
        if any(timestamp(r['verifiedAt']) > now or (r.get('expiresAt') and timestamp(r['expiresAt']) < now) for r in records):
            raise ValueError('Authority record expired or future')
    elif state == 'HASH_VERIFIED_PROVENANCE':
        if row['id'] != 'paper-history':
            raise ValueError('Unexpected provenance gate')
        registry = read_json(ROOT / 'ops/readiness/requirements.json')
        expected = next(g['historicalSha256'] for g in registry['gates'] if g['id'] == row['id'])
        bundle = safe_local(registered['bundle'])
        envelope = read_json(bundle / 'manifest.json')
        snapshot = next(a for a in envelope['artifacts'] if a['role'] == 'historical-snapshot')
        if digest(bundle / 'manifest.json') != payload['manifestSha256'] or digest(bundle / snapshot['path']) != expected:
            raise ValueError('Historical hash mismatch')
        custody = next(a for a in envelope['artifacts'] if a['role'] == 'custody-record')
        authority_references = [read_json(bundle / custody['path'])['custodyReference']]
    elif state not in ('STAGED_UNAUTHENTICATED', 'REJECTED', 'SUPERSEDED'):
        raise ValueError('Unsupported watch submission state')
    return dict(state=state, gateStatus=gate['status'], reason=entry.get('reason'),
                manifestSha256=payload['manifestSha256'], watchSha256=payload['watchSha256'],
                authorityReferences=authority_references, sourceIdentity=envelope.get('sourceIdentity'),
                environmentId=envelope.get('environmentId'), authorizationReference=envelope.get('authorizationReference'),
                requiredRoles=row['requiredEvidence']['roles'],
                submittedRoles=[a.get('role') for a in envelope.get('artifacts', []) if isinstance(a, dict)],
                criterionApplicable=entry.get('gate') == row['id'],
                supersedesManifestSha256=envelope.get('supersedesManifestSha256'),
                integrity='VERIFIED' if entry.get('manifestSha256') == payload['manifestSha256'] else 'NOT_VERIFIED',
                criterionChecks=gate['checks'], dependencies=gate['dependencies'])


def apply_event(tracker, rows, event):
    action, p, at = event['action'], event['payload'], event['at']
    row = next((r for r in rows if r['id'] == event['request']), None)
    if row is None:
        raise ValueError('Unknown request')
    timestamp(at)
    if row['status'] == 'CLOSED':
        raise ValueError('Closed request is read-only')
    occurred = p.get('occurredAt', at)
    if timestamp(occurred) > timestamp(at):
        raise ValueError('Communication cannot occur after its recording')
    occurred = timestamp(occurred).astimezone(dt.timezone.utc).isoformat().replace('+00:00', 'Z')
    if action == 'ready':
        require_text(p, 'reference')
        if row['status'] not in ('NOT_CONTACTED', 'OWNER_DECISION_PENDING'):
            raise ValueError('Request cannot be prepared in this state')
        row['status'] = 'READY_TO_SEND'
    elif action == 'sent':
        require_text(p, 'reference', 'authorizationReference')
        if row['status'] != 'READY_TO_SEND':
            raise ValueError('Prepare the draft before recording an authorized send')
        config = schedule_config(p.get('schedule', tracker['schedule']))
        row.update(status='SENT', issuedAt=occurred, nextFollowUp=business_date(occurred[:10], config['firstBusinessDays'], config['holidays']),
                   schedule=copy.deepcopy(config), reminderCount=0)
    elif action in ('acknowledge', 'in-progress'):
        require_text(p, 'reference')
        if row['status'] not in ('SENT', 'ACKNOWLEDGED', 'IN_PROGRESS', 'SUBMITTED', 'STAGED_UNAUTHENTICATED', 'AUTHENTICATED', 'REJECTED'):
            raise ValueError('No sent request to acknowledge or progress')
        if not row['issuedAt'] or timestamp(occurred) < timestamp(row['issuedAt']):
            raise ValueError('Communication predates the request')
        row['status'] = 'ACKNOWLEDGED' if action == 'acknowledge' else 'IN_PROGRESS'
    elif action == 'follow-up':
        require_text(p, 'reference', 'authorizationReference')
        if not row['issuedAt'] or row.get('paused') or row['nextFollowUp'] is None:
            raise ValueError('No active follow-up schedule')
        if timestamp(occurred) < timestamp(row.get('lastFollowUp') or row['issuedAt']):
            raise ValueError('Follow-up predates the previous communication')
        count = row.get('reminderCount', 0) + 1
        if count > 2:
            raise ValueError('Escalation requires a separate manual decision')
        config = row['schedule']
        interval = config['secondBusinessDays'] if count == 1 else config['escalationBusinessDays']
        row.update(lastFollowUp=occurred, reminderCount=count,
                   nextFollowUp=business_date(row['issuedAt'][:10], interval, config['holidays']))
    elif action == 'pause':
        require_text(p, 'reference')
        if row.get('paused'):
            raise ValueError('Already paused')
        row['paused'] = True
    elif action == 'resume':
        require_text(p, 'reference')
        if not row.get('paused'):
            raise ValueError('Request is not paused')
        row['paused'] = False
    elif action == 'reschedule':
        require_text(p, 'reference', 'date')
        date(p['date'])
        if not row['issuedAt']:
            raise ValueError('An unsent request has no follow-up to reschedule')
        row['nextFollowUp'] = p['date']
    elif action == 'register-submission':
        require_text(p, 'bundle', 'manifestSha256')
        if not HEX.fullmatch(p['manifestSha256']) or any(s['manifestSha256'] == p['manifestSha256']
                for r in rows for s in r['submissions']):
            raise ValueError('Invalid or duplicate submission')
        row['submissions'].append(dict(bundle=p['bundle'], manifestSha256=p['manifestSha256'], receivedAt=at, state='SUBMITTED'))
        row.update(submissionStatus='SUBMITTED', authenticationStatus='UNVERIFIED', validationStatus='NOT_STARTED', status='SUBMITTED')
    elif action == 'validate-submission':
        proof = p.get('_verifiedResult')
        if not proof or proof['manifestSha256'] != p['manifestSha256'] or proof['watchSha256'] != p['watchSha256']:
            raise ValueError('Verified watch result required')
        target = next(s for s in row['submissions'] if s['manifestSha256'] == p['manifestSha256'])
        target.update(proof, watch=p['watch'], watchSha256=p['watchSha256'])
        state = proof['state']
        row.update(submissionStatus=state, validationStatus=state, authenticationStatus=(
            'AUTHENTICATED' if state == 'AUTHENTICATED' else 'HASH_VERIFIED' if state == 'HASH_VERIFIED_PROVENANCE' else 'UNVERIFIED'),
            status='AUTHENTICATED' if state == 'AUTHENTICATED' else 'REJECTED' if state == 'REJECTED'
            else 'SUPERSEDED' if state == 'SUPERSEDED' else 'SUBMITTED' if state == 'HASH_VERIFIED_PROVENANCE'
            else 'STAGED_UNAUTHENTICATED')
    elif action == 'close':
        require_text(p, 'decisionReference')
        proof = p.get('_verifiedResult')
        if not proof or proof['manifestSha256'] != p['manifestSha256'] or proof['watchSha256'] != p['watchSha256']:
            raise ValueError('Verified watch result required')
        if proof['state'] not in ('AUTHENTICATED', 'HASH_VERIFIED_PROVENANCE') or proof['gateStatus'] not in (
                'PASS_TARGET', 'PASS_OWNER_APPROVED', 'PASS_LOCAL'):
            raise ValueError('Formal closure evidence is required')
        if p['decisionReference'] not in proof['authorityReferences']:
            raise ValueError('Closure reference must match the verified authority record')
        row.update(status='CLOSED', nextFollowUp=None, closureReference=p['decisionReference'])
    else:
        raise ValueError('Unsupported action')
    row['communicationHistory'].append(dict(action=action, at=at, payload=copy.deepcopy(p)))


def replay(tracker, events, as_of=None):
    rows = copy.deepcopy(tracker['requests'])
    for row in rows:
        row['submissions'] = []
        row['paused'] = False
    previous, last, sequence = TRACKER_PIN, None, 0
    if not events.exists():
        return rows
    for line in events.read_text(encoding='utf-8').splitlines():
        event = json.loads(line)
        signature = event.pop('sha256')
        if (event['previousSha256'] != previous or event['sequence'] != sequence + 1 or
                fingerprint(event) != signature or (last and timestamp(event['at']) < last)):
            raise ValueError('Journal chain or chronology mismatch')
        last = timestamp(event['at'])
        sequence += 1
        previous = signature
        apply_event(tracker, rows, event)
    if as_of:
        date(as_of)
        if last and last.date() > date(as_of):
            # Reconstruct a historical view after verifying the entire chain.
            rows = copy.deepcopy(tracker['requests'])
            for row in rows:
                row.update(submissions=[], paused=False)
            for line in events.read_text(encoding='utf-8').splitlines():
                event = json.loads(line)
                if timestamp(event['at']).date() <= date(as_of):
                    apply_event(tracker, rows, event)
    return rows


def append_event(tracker, events, request, action, payload, at):
    at = timestamp(at).astimezone(dt.timezone.utc).isoformat().replace('+00:00', 'Z')
    if '_verifiedResult' in payload:
        raise ValueError('Verification results cannot be supplied manually')
    events.parent.mkdir(parents=True, exist_ok=True)
    lock = events.with_suffix(events.suffix + '.lock')
    fd = os.open(lock, os.O_CREAT | os.O_EXCL | os.O_WRONLY)
    try:
        os.close(fd)
        rows = replay(tracker, events)
        lines = events.read_text(encoding='utf-8').splitlines() if events.exists() else []
        previous = json.loads(lines[-1])['sha256'] if lines else TRACKER_PIN
        if lines and timestamp(at) < timestamp(json.loads(lines[-1])['at']):
            raise ValueError('Events must be chronological')
        payload = copy.deepcopy(payload)
        if action in ('validate-submission', 'close'):
            row = next((r for r in rows if r['id'] == request), None)
            if row is None:
                raise ValueError('Unknown request')
            payload['_verifiedResult'] = verify_submission(tracker, row, payload)
        event = dict(sequence=len(lines) + 1, previousSha256=previous, request=request, action=action, payload=payload, at=at)
        apply_event(tracker, rows, event)
        event['sha256'] = fingerprint(event)
        with events.open('a', encoding='utf-8', newline='\n') as stream:
            stream.write(canonical(event).decode() + '\n')
            stream.flush()
            os.fsync(stream.fileno())
        return event
    finally:
        lock.unlink()


def status_report(tracker, rows, as_of):
    today = date(as_of)
    overdue = sorted(r['id'] for r in rows if r.get('nextFollowUp') and not r.get('paused') and
                     r['status'] != 'CLOSED' and date(r['nextFollowUp']) < today)
    escalations = sorted(r['id'] for r in rows if r.get('issuedAt') and not r.get('paused') and r['status'] != 'CLOSED'
                         and business_date(r['issuedAt'][:10], r['schedule']['escalationBusinessDays'],
                                           r['schedule']['holidays']) <= as_of)
    return dict(schemaVersion=1, asOf=as_of, sourceIdentity=tracker.get('activeSourceIdentity', tracker['sourceIdentity']),
                baselineSourceIdentity=tracker['sourceIdentity'], requests=rows, escalationCandidates=escalations,
                overdue=overdue, ownerDecisions=[r['id'] for r in rows if r['kind'] in ('owner', 'authorization') and r['status'] != 'CLOSED'])


def workspace_output(name):
    path = Path(name).resolve()
    if not path.is_relative_to(ROOT):
        raise ValueError('Output must be inside the workspace')
    return path


def new_output(name):
    path = workspace_output(name)
    if not any(path.is_relative_to(ROOT / folder) for folder in ('.local', 'docs/closure')):
        raise ValueError('New tracker outputs must be under .local or docs/closure')
    return path


def run_watch(args):
    command = [sys.executable, '-B', str(ROOT / 'ops/external-intake/closure_watch.py')]
    for flag, value in (('--intake-policy', args.intake_policy), ('--intake-policy-sha256', args.intake_sha256),
                        ('--trust-policy', args.trust_policy), ('--trust-sha256', args.trust_sha256)):
        if value:
            command.extend([flag, value])
    result = subprocess.run(command, cwd=ROOT, capture_output=True, text=True, check=False)
    if result.returncode:
        raise ValueError('Closure watch failed: ' + result.stderr.strip())
    return json.loads(result.stdout)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--events', default=str(EVENTS), help='Append-only journal path inside the workspace')
    parser.add_argument('--as-of', help='UTC date for reports')
    parser.add_argument('--schedule', help='Local JSON schedule for newly recorded sends')
    sub = parser.add_subparsers(dest='command', required=True)
    for name in ('list', 'owners', 'overdue', 'report'):
        p = sub.add_parser(name)
        if name == 'report':
            p.add_argument('--output')
    p = sub.add_parser('generate-drafts')
    p.add_argument('--output', required=True)
    p = sub.add_parser('generate-escalations')
    p.add_argument('--output', required=True)
    actions = ('ready', 'sent', 'follow-up', 'acknowledge', 'in-progress', 'pause', 'resume', 'reschedule',
               'register-submission', 'validate-submission', 'close')
    for name in actions:
        p = sub.add_parser(name)
        p.add_argument('request')
        p.add_argument('--at', required=True, help='Actual timestamp with timezone')
        p.add_argument('--reference')
        if name in ('sent', 'follow-up', 'acknowledge', 'in-progress'):
            p.add_argument('--occurred-at', help='Actual communication time when recorded later')
        if name in ('sent', 'follow-up'):
            p.add_argument('--authorization-reference', required=True)
        if name == 'reschedule':
            p.add_argument('--date', required=True)
        if name == 'register-submission':
            p.add_argument('--bundle', required=True)
        if name in ('register-submission', 'validate-submission', 'close'):
            p.add_argument('--manifest-sha256', required=True)
        if name in ('validate-submission', 'close'):
            p.add_argument('--intake-policy', required=True)
            p.add_argument('--intake-sha256', required=True)
            p.add_argument('--trust-policy')
            p.add_argument('--trust-sha256')
        if name == 'close':
            p.add_argument('--decision-reference', required=True)
    p = sub.add_parser('watch')
    p.add_argument('--intake-policy')
    p.add_argument('--intake-sha256')
    p.add_argument('--trust-policy')
    p.add_argument('--trust-sha256')
    args = parser.parse_args()
    tracker = load_tracker()
    events = workspace_output(args.events)
    if events != EVENTS and not (events.is_relative_to(ROOT / '.local') and events.suffix == '.jsonl'):
        raise ValueError('Use the default journal or a .jsonl journal under .local')
    if args.command == 'watch':
        result = run_watch(args)
    elif args.command == 'generate-drafts':
        from followup_drafts import write_drafts
        result = dict(drafts=write_drafts(tracker, new_output(args.output)), sent=0)
    elif args.command == 'generate-escalations':
        from followup_drafts import write_escalations
        as_of = args.as_of or dt.datetime.now(dt.timezone.utc).date().isoformat()
        report = status_report(tracker, replay(tracker, events, as_of), as_of)
        result = dict(drafts=write_escalations(report, new_output(args.output)), sent=0)
    elif args.command in ('list', 'owners', 'overdue', 'report'):
        as_of = args.as_of or dt.datetime.now(dt.timezone.utc).date().isoformat()
        report = status_report(tracker, replay(tracker, events, as_of), as_of)
        if args.command == 'list':
            result = [dict(id=r['id'], status=r['status'], nextFollowUp=r['nextFollowUp']) for r in report['requests']]
        elif args.command == 'owners':
            result = [r for r in report['requests'] if r['id'] in report['ownerDecisions']]
        elif args.command == 'overdue':
            result = dict(overdue=report['overdue'], escalationCandidates=report['escalationCandidates'])
        else:
            result = report
            if args.output:
                with new_output(args.output).open('x', encoding='utf-8') as stream:
                    json.dump(result, stream, indent=2)
                    stream.write('\n')
    else:
        if timestamp(args.at) > dt.datetime.now(dt.timezone.utc):
            raise ValueError('Recorded activity cannot be in the future')
        payload = {}
        if args.reference:
            payload['reference'] = args.reference
        for attr, key in (('authorization_reference', 'authorizationReference'), ('date', 'date'),
                          ('bundle', 'bundle'), ('manifest_sha256', 'manifestSha256'),
                          ('decision_reference', 'decisionReference'), ('occurred_at', 'occurredAt')):
            if getattr(args, attr, None):
                payload[key] = getattr(args, attr)
        if args.command == 'sent' and args.schedule:
            payload['schedule'] = schedule_config(read_json(workspace_output(args.schedule)))
        if args.command == 'register-submission':
            bundle = safe_local(args.bundle)
            if not any(bundle.is_relative_to(ROOT / folder) for folder in
                       ('docs/intake/submissions', '.local/closure-intake')):
                raise ValueError('Register a bundle from a designated gate intake inbox')
            if digest(bundle / 'manifest.json') != args.manifest_sha256:
                raise ValueError('Received manifest differs from the supplied digest')
            payload['bundle'] = bundle.relative_to(ROOT).as_posix()
        if args.command in ('validate-submission', 'close'):
            rows = replay(tracker, events)
            row = next((r for r in rows if r['id'] == args.request), None)
            if not row or not any(s['manifestSha256'] == args.manifest_sha256 for s in row['submissions']):
                raise ValueError('Register the submission before validation')
            fresh = run_watch(args)
            payload.update(watch=fresh['package'], watchSha256=fresh['manifestSha256'])
            if args.trust_policy:
                payload.update(trustPolicy=args.trust_policy, trustSha256=args.trust_sha256)
        result = append_event(tracker, events, args.request, args.command, payload, args.at)
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
        print('Follow-up operation rejected:', error, file=sys.stderr)
        raise SystemExit(1)
