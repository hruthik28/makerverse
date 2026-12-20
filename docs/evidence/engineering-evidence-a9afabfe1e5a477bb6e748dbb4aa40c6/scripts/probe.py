"""Local disposable database plans and HTTP export interruption observations."""
import argparse
import http.client
import json
import os
from pathlib import Path
import secrets
import socket
import struct
import subprocess
import sys
import threading
import time
import uuid

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT/'ops/technical-evidence'))
from measure import docker, owned_database

def main():
    p=argparse.ArgumentParser()
    for name in ('project','context','output'): p.add_argument('--'+name,required=True)
    a=p.parse_args(); db=owned_database(a.project,a.context)
    out=Path(a.output).resolve()
    if out.parent != (ROOT/'docs/evidence').resolve() or not out.name.startswith('engineering-local-'):
        raise ValueError('Unexpected output path')
    app_id=docker(a.context,'ps','-q','--filter',f'label=com.docker.compose.project={a.project}',
                  '--filter','label=com.docker.compose.service=app')
    if not app_id: raise RuntimeError('Owned app missing')
    image=docker(a.context,'inspect','--format','{{.Image}}',app_id)
    subprocess.run([sys.executable,'-B',str(ROOT/'ops/engineering-hardening/scan.py'),
                    '--image',image,'--output',str(out/'application-scan')],check=True,timeout=240)
    build_tag=a.project+'-buildcheck:local'
    try:
        docker(a.context,'build','--target','build','--tag',build_tag,str(ROOT/'backend'))
        subprocess.run([sys.executable,'-B',str(ROOT/'ops/engineering-hardening/scan.py'),
                        '--image',build_tag,'--output',str(out/'build-scan')],check=True,timeout=240)
    finally:
        # Remove only the unique tag created for this disposable run.
        subprocess.run(['docker','--context',a.context,'image','rm',build_tag],capture_output=True,timeout=90)
    def sql(s):
        return docker(a.context,'exec',db,'psql','-X','-q','-U','postgres','-d','makerverse',
                      '-v','ON_ERROR_STOP=1','-At','-c',s)
    owner=str(uuid.uuid4()); other=str(uuid.uuid4())
    sql(f"""INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,password_hash,
      created_at,updated_at,password_changed_at) VALUES
      ('{owner}','bench-a@example.invalid','ACTIVE',now(),'unused',now(),now(),now()),
      ('{other}','bench-b@example.invalid','ACTIVE',now(),'unused',now(),now(),now());
      INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version)
      SELECT gen_random_uuid(),CASE WHEN g<=8000 THEN '{owner}'::uuid ELSE '{other}'::uuid END,
      'BOOK','Project '||lpad(g::text,6,'0'),now()-(g/4)*interval '1 second',
      now()-(g/5)*interval '1 second',0,1 FROM generate_series(1,10000) g;
      ANALYZE project; ANALYZE project_revision;""")
    select="""SELECT p.id,p.studio_type,p.name,p.created_at,p.updated_at,p.current_version,r.id
      FROM public.project p LEFT JOIN public.project_revision r ON r.project_id=p.id
      AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version"""
    def original(column, direction, extra=''):
        return select+f" WHERE p.owner_user_id='{owner}'::uuid AND (p.current_version=0 OR r.id IS NOT NULL) {extra} ORDER BY {column} {direction},p.id {direction} LIMIT 20"
    def candidate(column, direction, extra=''):
        return f"""WITH page AS MATERIALIZED (
          SELECT p.* FROM public.project p WHERE p.owner_user_id='{owner}'::uuid
          AND (p.current_version=0 OR EXISTS (SELECT 1 FROM public.project_revision r
            WHERE r.project_id=p.id AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version))
          {extra} ORDER BY {column} {direction},p.id {direction} LIMIT 20)
          SELECT p.id,p.studio_type,p.name,p.created_at,p.updated_at,p.current_version,r.id
          FROM page p LEFT JOIN public.project_revision r ON r.project_id=p.id
          AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version
          ORDER BY {column} {direction},p.id {direction}"""
    def profile(query):
        return json.loads(sql('EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) '+query))[0]
    plans={}
    for column in ('p.updated_at','p.created_at','p.name COLLATE "C"'):
        for direction in ('ASC','DESC'):
            key=column+' '+direction
            old,new=original(column,direction),candidate(column,direction)
            if sql(old)!=sql(new): raise RuntimeError('Candidate ordering differs: '+key)
            plans[key]={'original':[profile(old) for _ in range(3)],
                        'candidate':[profile(new) for _ in range(3)]}
    index={}
    try:
        sql('CREATE INDEX engineering_project_trial_idx ON project(owner_user_id,updated_at DESC,id DESC)')
        sql('ANALYZE project')
        index['bytes']=int(sql("SELECT pg_relation_size('engineering_project_trial_idx')"))
        index['plans']={str(i):profile(original('p.updated_at','DESC')) for i in range(3)}
    finally:
        sql('DROP INDEX IF EXISTS engineering_project_trial_idx')
    index['removed']=sql("SELECT to_regclass('engineering_project_trial_idx') IS NULL")=='t'
    (out/'database.json').write_text(json.dumps(dict(fixtureRows=10000,ownerRows=8000,plans=plans,
        trialIndex=index,scope='disposable-only'),indent=2)+'\n',encoding='utf-8')

    cookie,token='', ''
    def request(method,path,body=None,auth=True):
        headers={'Origin':'http://127.0.0.1:5173','Accept':'*/*'}
        if auth: headers.update({'Cookie':cookie,'X-CSRF-TOKEN':token})
        if body is not None: headers['Content-Type']='application/json'
        c=http.client.HTTPConnection('127.0.0.1',8080,timeout=90)
        try:
            c.request(method,path,json.dumps(body) if body is not None else None,headers)
            r=c.getresponse(); return r.status,r.read(),r.getheaders()
        finally: c.close()
    def data(result, statuses=(200,)):
        if result[0] not in statuses: raise RuntimeError(f'HTTP setup status {result[0]}')
        return json.loads(result[1])
    def cookies(headers):
        return '; '.join(v.split(';',1)[0] for k,v in headers if k.lower()=='set-cookie')
    r=request('GET','/api/v1/auth/csrf',auth=False); token=data(r)['csrfToken']; cookie=cookies(r[2])
    email='export-'+uuid.uuid4().hex+'@example.invalid'; password=secrets.token_urlsafe(32)
    data(request('POST','/api/v1/auth/registrations',dict(email=email,password=password)),(200,202))
    sql(f"UPDATE app_user SET registration_status='ACTIVE',email_verified_at=now(),registration_expires_at=NULL WHERE email_normalized='{email}'")
    r=request('POST','/api/v1/auth/login',dict(email=email,password=password)); token=data(r)['csrfToken']; cookie=cookies(r[2])
    placements=[dict(placementId=str(uuid.uuid4()),partCode='unit',color='red',x=0,y=0,z=i,rotationCode='0') for i in range(2000)]
    saved=data(request('POST','/api/v1/brick/saved-configurations',
        dict(configuration=dict(studio='BRICK',catalogueVersion=1,placements=placements,inventory=[]))),(201,))
    path='/api/v1/projects/'+saved['projectId']+'/exports'
    body=json.dumps(dict(revisionId=saved['revisionId'],format='PDF')).encode()
    def revision():
        return sql(f"SELECT current_version FROM project WHERE id='{uuid.UUID(saved['projectId'])}'")
    def begin():
        c=http.client.HTTPConnection('127.0.0.1',8080,timeout=90)
        c.request('POST',path,body,{'Origin':'http://127.0.0.1:5173','Cookie':cookie,'X-CSRF-TOKEN':token,
                                 'Content-Type':'application/json','Accept':'application/pdf'})
        return c
    before=revision()
    c=begin(); time.sleep(.15)
    if c.sock:
        c.sock.setsockopt(socket.SOL_SOCKET,socket.SO_LINGER,struct.pack('hh',1,0))
    c.close()
    time.sleep(4)
    c=begin()
    try:
        response=c.getresponse(); status=response.status; partial=response.read(32)
        length=int(response.getheader('Content-Length') or 0)
        if status!=200 or not partial.startswith(b'%PDF') or length<=len(partial):
            raise RuntimeError('Partial PDF response not established')
        if c.sock: c.sock.setsockopt(socket.SOL_SOCKET,socket.SO_LINGER,struct.pack('hh',1,0))
    finally: c.close()
    time.sleep(1)
    app=docker(a.context,'ps','-q','--filter',f'label=com.docker.compose.project={a.project}',
               '--filter','label=com.docker.compose.service=app')
    if not app: raise RuntimeError('Owned app missing')
    stats_before=docker(a.context,'stats','--no-stream','--format','{{json .}}',app)
    sent=threading.Event(); outcome={}
    def export():
        try:
            c=begin(); sent.set()
            try:
                r=c.getresponse(); outcome['status']=r.status; outcome['bytes']=len(r.read())
            finally: c.close()
        except Exception as e: outcome['error']=type(e).__name__
        finally: sent.set()
    worker=threading.Thread(target=export); worker.start()
    if not sent.wait(10): raise RuntimeError('Export request was not sent')
    time.sleep(.15)
    try: docker(a.context,'stop','--time','10',app)
    finally: docker(a.context,'start',app)
    worker.join(90)
    if worker.is_alive(): raise RuntimeError('Export client did not terminate')
    started=time.monotonic()
    for _ in range(120):
        try:
            if request('GET','/api/v1/health/ready',auth=False)[0]==200: break
        except OSError: pass
        time.sleep(1)
    else: raise RuntimeError('App restart readiness failed')
    after=revision()
    if before!=after: raise RuntimeError('Export altered project revision')
    reopened=request('GET','/api/v1/brick/saved-configurations/'+saved['projectId']+'/revisions/1')
    if reopened[0]!=200: raise RuntimeError('Saved revision cannot reopen')
    stats_after=docker(a.context,'stats','--no-stream','--format','{{json .}}',app)
    tmp=docker(a.context,'exec',app,'sh','-c','find /tmp -maxdepth 2 -type f 2>/dev/null | wc -l')
    (out/'exports.json').write_text(json.dumps(dict(placements=2000,disconnectBeforeHeadersAttempted=True,
      partialStatus=status,partialBytes=len(partial),contentLength=length,shutdownRequestOutcome=outcome,
      readinessAfterRestartMs=(time.monotonic()-started)*1000,revisionBefore=before,revisionAfter=after,
      reopenedStatus=reopened[0],appStatsBefore=json.loads(stats_before),appStatsAfter=json.loads(stats_after),
      tmpFileCountAfterRestart=int(tmp),limitations=['Pre-header disconnect and shutdown timing are attempts; server-side generation overlap is not instrumented.',
      'Container memory is a point-in-time sample. Temporary file count is not a per-export leak proof.']),indent=2)+'\n',encoding='utf-8')
if __name__=='__main__': main()
