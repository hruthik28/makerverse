"""Isolated synthetic V19 -> dump/restore -> V21 rehearsal. No target credentials."""
import hashlib
import os
import subprocess
import time
import uuid


def run(args, data=None):
    p = subprocess.run(args, input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if p.returncode:
        raise RuntimeError('command failed: ' + args[1] + ' ' + p.stderr.decode(errors='replace')[-1000:])
    return p.stdout


def dex(cid, *args, data=None):
    return run(['docker', 'exec', '-i', cid, *args], data)


if os.environ.get('DOCKER_HOST') or os.environ.get('DOCKER_CONTEXT'):
    raise SystemExit('Explicit Docker endpoints are not permitted')
if subprocess.check_output(['docker', 'context', 'show'], text=True).strip() != 'desktop-linux':
    raise SystemExit('A local Docker Desktop Linux context is required')

ids = []
try:
    for _ in range(2):
        name = 'makerverse-db-rehearsal-' + uuid.uuid4().hex
        cid = run(['docker', 'create', '--pull', 'never', '--network', 'none', '--name', name,
                   '-e', 'POSTGRES_HOST_AUTH_METHOD=trust', 'postgres:17']).decode().strip()
        ids.append(cid)
        run(['docker', 'start', cid])
        for attempt in range(60):
            p = subprocess.run(['docker', 'exec', cid, 'pg_isready', '-h', '127.0.0.1', '-U', 'postgres'],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            if p.returncode == 0:
                break
            time.sleep(1)
        else:
            raise RuntimeError('readiness timeout')
        dex(cid, 'psql', '-U', 'postgres', '-v', 'ON_ERROR_STOP=1', '-c',
            'CREATE ROLE makerverse_app; CREATE ROLE makerverse_migrator;')
        dex(cid, 'createdb', '-U', 'postgres', 'makerverse')
        dex(cid, 'psql', '-U', 'postgres', '-d', 'makerverse', '-v', 'ON_ERROR_STOP=1', '-c',
            'GRANT USAGE, CREATE ON SCHEMA public TO makerverse_migrator; GRANT USAGE ON SCHEMA public TO makerverse_app;')
    source, target = ids
    commit = 'd589c98b63f56682177a096f366fc5aaa653f19d'
    paths = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', commit,
        'backend/src/main/resources/db/migration'], text=True).splitlines()
    files = {int(p.rsplit('/', 1)[-1].split('__')[0][1:]): subprocess.check_output(
        ['git', 'show', commit + ':' + p]) for p in paths}

    def migrate(cid, nums):
        sql = b'SET ROLE makerverse_migrator;\n' + b'\n'.join(files[n] for n in nums)
        dex(cid, 'psql', '-U', 'postgres', '-d', 'makerverse', '-v', 'ON_ERROR_STOP=1',
            '--single-transaction', '-q', data=sql)

    migrate(source, range(1, 20))
    signature = """WITH parts AS (
      SELECT 'column' AS kind, c.relname || '.' || a.attname AS name,
        concat_ws('|', format_type(a.atttypid,a.atttypmod),a.attnotnull,
          coalesce(pg_get_expr(d.adbin,d.adrelid),'')) AS definition
      FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
      JOIN pg_attribute a ON a.attrelid=c.oid AND a.attnum>0 AND NOT a.attisdropped
      LEFT JOIN pg_attrdef d ON d.adrelid=c.oid AND d.adnum=a.attnum
      WHERE n.nspname='public' AND c.relkind IN ('r','p') AND c.relname<>'flyway_schema_history'
      UNION ALL
      SELECT 'constraint', c.relname || '.' || k.conname, pg_get_constraintdef(k.oid)
      FROM pg_constraint k JOIN pg_class c ON c.oid=k.conrelid
      JOIN pg_namespace n ON n.oid=c.relnamespace
      WHERE n.nspname='public' AND c.relkind IN ('r','p') AND c.relname<>'flyway_schema_history'
    ) SELECT count(*),md5(string_agg(kind || '|' || name || '|' || definition,E'\\n' ORDER BY kind,name)) FROM parts;"""
    print('V19 schema column/constraint signature', dex(source, 'psql', '-U', 'postgres', '-d',
        'makerverse', '-At', '-c', signature).decode().strip())
    fixture = b"""SET ROLE makerverse_app;
    INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,created_at,updated_at,password_changed_at,password_hash) VALUES ('00000000-0000-0000-0000-000000000001','synthetic@example.invalid','ACTIVE',now(),now(),now(),now(),'synthetic');
    INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at) VALUES ('00000000-0000-0000-0000-000000000002','00000000-0000-0000-0000-000000000001','BOOK','Synthetic book',now(),now());"""
    dex(source, 'psql', '-U', 'postgres', '-d', 'makerverse', '-v', 'ON_ERROR_STOP=1', '-q', data=fixture)
    backup = dex(source, 'pg_dump', '-U', 'postgres', '-d', 'makerverse', '--format=custom', '--schema=public')
    print('synthetic archive sha256', hashlib.sha256(backup).hexdigest(), 'bytes', len(backup))
    # The archive recreates public; remove only the fresh isolated target's empty schema.
    dex(target, 'psql', '-U', 'postgres', '-d', 'makerverse', '-v', 'ON_ERROR_STOP=1', '-c', 'DROP SCHEMA public;')
    dex(target, 'pg_restore', '-U', 'postgres', '-d', 'makerverse', '--exit-on-error', data=backup)
    migrate(target, [20, 21])
    sql = "SELECT (SELECT count(*) FROM project WHERE studio_type='BOOK' AND name='Synthetic book') AS preserved_book, has_table_privilege('makerverse_app','project_member','INSERT') AS member_insert, has_table_privilege('makerverse_app','project_assistance','UPDATE') AS assistance_update, (SELECT count(*) FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace WHERE n.nspname='public' AND p.proconfig @> ARRAY['search_path=pg_catalog, public, pg_temp']) AS pinned_functions;"
    print(dex(target, 'psql', '-U', 'postgres', '-d', 'makerverse', '-At', '-c', sql).decode().strip())
    print('Synthetic V19 archive restore and V20/V21 forward migration PASS')
finally:
    for cid in ids:
        p = subprocess.run(['docker', 'rm', '-f', '-v', cid], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        print('cleanup', cid[:12], p.returncode)
