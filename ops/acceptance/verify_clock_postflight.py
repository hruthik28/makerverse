"""Read-only post-provision clock observations. Never advances the clock."""
import argparse
import json
import math
import os
import subprocess
import uuid

from verify_runtime_tls import connection_info, statements, summarize


def positive_finite(value):
    try:
        return type(value) in (int, float) and value > 0 and math.isfinite(value)
    except OverflowError:
        return False


def clock_sql(lineage, epoch, role):
    lineage_id, epoch_id = uuid.UUID(lineage), uuid.UUID(epoch)
    if (str(lineage_id) != lineage or str(epoch_id) != epoch
            or not lineage_id.int or not epoch_id.int or lineage_id == epoch_id):
        raise ValueError('Distinct canonical nonzero clock identities required')
    # Reuse role validation before interpolating the role.
    statements(role)
    sample = f"""SELECT json_build_object(
        'roleMatches', session_user = '{role}', 'primary', NOT pg_is_in_recovery(),
        'backendPid', pg_backend_pid(), 'postgresTls', (SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()),
        'clock', (SELECT json_build_object('state', lifecycle_state,
          'lineageMatches', lineage_id = '{lineage}'::uuid,
          'epochMatches', authority_epoch = '{epoch}'::uuid,
          'watermark', extract(epoch FROM watermark_at),
          'primaryTime', extract(epoch FROM clock_timestamp()),
          'initialized', initialized_at IS NOT NULL AND transition_id IS NOT NULL
             AND length(btrim(provisioning_evidence_ref)) > 0
        ) FROM public.database_clock_watermark WHERE singleton),
        'directUpdate', has_table_privilege(session_user, 'public.database_clock_watermark', 'UPDATE'),
        'canAdvance', has_function_privilege(session_user, 'public.advance_database_clock_watermark(uuid,uuid)', 'EXECUTE')
    )::text;"""
    return '\n'.join(['BEGIN READ ONLY;', sample, 'COMMIT;'] * 3) + '\n'


def assess(output):
    rows = [json.loads(line, parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Invalid number')))
            for line in output.splitlines() if line.strip()]
    if len(rows) != 3 or any(set(r) != {'roleMatches', 'primary', 'backendPid', 'postgresTls',
                                        'clock', 'directUpdate', 'canAdvance'} for r in rows):
        raise ValueError('Invalid observation')
    tls = summarize('\n'.join(json.dumps({k: r[k] for k in
                    ('roleMatches', 'primary', 'backendPid', 'postgresTls')}) for r in rows))
    clocks = [r['clock'] for r in rows]
    valid = all(isinstance(c, dict) and set(c) == {'state', 'lineageMatches', 'epochMatches',
                    'initialized', 'watermark', 'primaryTime'} and c.get('state') == 'ACTIVE'
                and c.get('lineageMatches') is True and c.get('epochMatches') is True
                and c.get('initialized') is True
                and positive_finite(c.get('watermark')) and positive_finite(c.get('primaryTime')) for c in clocks)
    monotonic = valid and all(a['watermark'] <= b['watermark'] and a['primaryTime'] <= b['primaryTime']
                              for a, b in zip(clocks, clocks[1:]))
    # A read-only sample may legitimately have an old watermark. A watermark
    # over 100 ms ahead of the primary exceeds the approved clock bound.
    not_ahead = valid and all(c['watermark'] - c['primaryTime'] <= 0.1 for c in clocks)
    privileges = all(r['directUpdate'] is False and r['canAdvance'] is True for r in rows)
    return {'status': 'PASS' if tls['status'] == 'PASS' and monotonic and not_ahead and privileges else 'BLOCKED',
            'tlsAndSampledAffinity': tls['status'] == 'PASS', 'activeExpectedIdentity': valid,
            'nondecreasingSamples': monotonic, 'watermarkWithinFutureBound': not_ahead,
            'restrictedRuntimePrivileges': privileges,
            'limitation': 'Read-only samples do not prove clock advancement, trusted time, fencing or recovery.'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('service', 'host', 'database', 'root-cert', 'runtime-role', 'lineage', 'epoch',
                 'authorization-reference'):
        parser.add_argument('--' + name, required=True)
    parser.add_argument('--execute-readonly', action='store_true')
    args = parser.parse_args()
    if not args.execute_readonly or not args.authorization_reference.strip():
        parser.error('An approved read-only window is required')
    try:
        info = connection_info(args.service, args.host, args.database, args.root_cert)
        sql = clock_sql(args.lineage, args.epoch, args.runtime_role)
        env = {k: v for k, v in os.environ.items()
               if not k.upper().startswith('PG') or k.upper() in {'PGSERVICEFILE', 'PGPASSFILE'}}
        result = subprocess.run(['psql', '-X', '-qAt', '-w', '-v', 'ON_ERROR_STOP=1', '--dbname', info],
                                input=sql, text=True, capture_output=True, timeout=40, env=env, check=False)
        if result.returncode:
            raise ValueError('Database query failed')
        report = assess(result.stdout)
    except (OSError, ValueError, TypeError, KeyError, subprocess.SubprocessError):
        report = {'status': 'BLOCKED', 'reason': 'Connection, input or response validation failed'}
    print(json.dumps(report, sort_keys=True))
    return 0 if report['status'] == 'PASS' else 1


if __name__ == '__main__':
    raise SystemExit(main())
