"""Compare real revision joins, keyset pages, index size and writes in an owned DB."""
import argparse
import json
from pathlib import Path
import sys
import uuid

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT/'ops/technical-evidence'))
from measure import docker, owned_database


def main():
    parser = argparse.ArgumentParser()
    for key in ('project','context','output'): parser.add_argument('--'+key, required=True)
    args = parser.parse_args()
    db = owned_database(args.project, args.context)
    out = Path(args.output).resolve()
    if out.parent != (ROOT/'docs/evidence').resolve() or not out.name.startswith('engineering-local-'):
        raise ValueError('Unexpected output path')

    def sql(statement):
        return docker(args.context, 'exec', db, 'psql', '-X', '-q', '-U', 'postgres', '-d', 'makerverse',
                      '-v', 'ON_ERROR_STOP=1', '-At', '-c', statement)

    owners = [str(uuid.uuid4()) for _ in range(4)]
    owner_values = ','.join(f"('{o}','bench-{o}@example.invalid','ACTIVE',now(),'unused',now(),now(),now())" for o in owners)
    sql(f"""BEGIN;
      INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,password_hash,
        created_at,updated_at,password_changed_at) VALUES {owner_values};
      INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version)
      SELECT gen_random_uuid(), CASE WHEN g<=8000 THEN '{owners[0]}'::uuid WHEN g<=10000 THEN '{owners[1]}'::uuid
        WHEN g<=14000 THEN '{owners[2]}'::uuid ELSE '{owners[3]}'::uuid END,
        'BOOK','Project '||lpad(g::text,6,'0'),now()-(g/4)*interval '1 second',
        now()-(g/5)*interval '1 second',CASE WHEN g%5=0 THEN 0 ELSE 2 END,1
      FROM generate_series(1,20000) g;
      INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,
        derivation_version,created_at,configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots)
      SELECT gen_random_uuid(),p.id,p.owner_user_id,v,'BOOK',1,'benchmark',p.created_at,
        decode(repeat('00',32),'hex'),'MAKERVERSE-CONFIG-CANON-1',decode('7b7d','hex'),'[]'::jsonb
      FROM project p CROSS JOIN generate_series(1,2) v
      WHERE p.owner_user_id IN ({','.join(repr(o)+'::uuid' for o in owners)}) AND p.current_version=2;
      INSERT INTO book_configuration(revision_id,canonical_configuration)
      SELECT id,decode('7b7d','hex') FROM project_revision
      WHERE owner_user_id IN ({','.join(repr(o)+'::uuid' for o in owners)});
      COMMIT; ANALYZE project; ANALYZE project_revision;""")

    def query(owner, col, direction, cursor, candidate=False, limit=20):
        cmp = '>' if direction == 'ASC' else '<'
        condition = '' if cursor is None else f" AND ({col} {cmp} {cursor[0]} OR ({col} = {cursor[0]} AND p.id {cmp} '{cursor[1]}'::uuid))"
        order = f' ORDER BY {col} {direction},p.id {direction} LIMIT {limit}'
        fields='p.id,p.studio_type,p.name,p.created_at,p.updated_at,p.current_version,r.id AS current_revision_id'
        join=' LEFT JOIN project_revision r ON r.project_id=p.id AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version'
        where=f" WHERE p.owner_user_id='{owner}'::uuid"
        if candidate:
            return f"""WITH page AS MATERIALIZED (SELECT p.* FROM project p {where} AND
              (p.current_version=0 OR EXISTS (SELECT 1 FROM project_revision r WHERE r.project_id=p.id
                AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version)) {condition} {order})
              SELECT {fields} FROM page p {join} ORDER BY {col} {direction},p.id {direction}"""
        return f'SELECT {fields} FROM project p {join} {where} AND (p.current_version=0 OR r.id IS NOT NULL) {condition} {order}'

    def rows(q): return json.loads(sql(f"SELECT coalesce(json_agg(t),'[]'::json) FROM ({q}) t"))
    def plan(q): return json.loads(sql('EXPLAIN (ANALYZE, BUFFERS, WAL, FORMAT JSON) '+q))[0]
    results = {}
    for phase in ('existing','trial_indexes'):
        if phase == 'trial_indexes':
            sql('CREATE INDEX residual_updated_idx ON project(owner_user_id,updated_at DESC,id DESC);'
                'CREATE INDEX residual_created_idx ON project(owner_user_id,created_at DESC,id DESC);'
                'CREATE INDEX residual_name_idx ON project(owner_user_id,name COLLATE "C" DESC,id DESC); ANALYZE project;')
        phase_data = {}
        for owner in (owners[0],owners[3]):
            for col, field in (('p.updated_at','updated_at'),('p.created_at','created_at'),('p.name COLLATE "C"','name')):
                for direction in ('ASC','DESC'):
                    for position, offset in (('first',0),('middle',2000),('deep',3500)):
                        cursor = None
                        if offset:
                            anchor = rows(query(owner,col,direction,None,limit=offset))[-1]
                            value = anchor[field].replace("'","''")
                            cast = 'text' if field=='name' else 'timestamptz'
                            cursor=(f"'{value}'::{cast}",str(uuid.UUID(anchor['id'])))
                        old,new=query(owner,col,direction,cursor),query(owner,col,direction,cursor,True)
                        actual=rows(old)
                        if not actual or actual != rows(new): raise RuntimeError('Page mismatch')
                        ids=','.join("'"+str(uuid.UUID(r['id']))+"'::uuid" for r in actual)
                        if sql(f"SELECT count(*) FROM project WHERE id IN ({ids}) AND owner_user_id='{owner}'::uuid") != str(len(actual)):
                            raise RuntimeError('Owner isolation mismatch')
                        key=f'{owner}/{col}/{direction}/{position}'
                        phase_data[key]={'original':[plan(old) for _ in range(2)],'candidate':[plan(new) for _ in range(2)]}
        sizes=json.loads(sql("SELECT coalesce(json_object_agg(indexrelname,pg_relation_size(indexrelid)),'{}'::json) FROM pg_stat_user_indexes WHERE relname='project'"))
        insert=f"INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version) SELECT gen_random_uuid(),'{owners[0]}'::uuid,'BOOK','Write '||g,now(),now(),0,1 FROM generate_series(1,500) g"
        update=f"UPDATE project SET updated_at=updated_at+interval '1 second' WHERE id IN (SELECT id FROM project WHERE owner_user_id='{owners[0]}'::uuid LIMIT 500)"
        def write(q): return json.loads(sql('BEGIN; EXPLAIN (ANALYZE, BUFFERS, WAL, FORMAT JSON) '+q+'; ROLLBACK;'))[0]
        phase_data['indexBytes']=sizes; phase_data['insert500']=write(insert); phase_data['update500']=write(update)
        results[phase]=phase_data
    sql('DROP INDEX residual_updated_idx; DROP INDEX residual_created_idx; DROP INDEX residual_name_idx;')
    with (out/'database.json').open('x',encoding='utf-8') as f:
        json.dump(dict(scope='disposable',projects=20000,savedRevisions=32000,
                       fixture='Synthetic structurally valid Book revisions, not domain payloads',results=results),f)
        f.write('\n')


if __name__ == '__main__': main()
