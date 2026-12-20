"""Observe real Brick export workers during local disconnects and app shutdown."""
import argparse
import http.client
import json
import os
from pathlib import Path
import re
import secrets
import socket
import struct
import sys
import threading
import time
import uuid

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'ops/technical-evidence'))
from measure import docker, owned_database


def main():
    p=argparse.ArgumentParser()
    for key in ('project','context','output'): p.add_argument('--'+key,required=True)
    a=p.parse_args(); db=owned_database(a.project,a.context); out=Path(a.output).resolve()
    if out.parent != (ROOT/'docs/evidence').resolve() or not out.name.startswith('engineering-local-'):
        raise ValueError('Unexpected output path')
    app=docker(a.context,'ps','-q','--filter',f'label=com.docker.compose.project={a.project}',
               '--filter','label=com.docker.compose.service=app')
    def sql(s): return docker(a.context,'exec',db,'psql','-X','-q','-U','postgres','-d','makerverse','-v','ON_ERROR_STOP=1','-At','-c',s)
    def events():
        return re.findall(r'Brick export \d+ (?:worker started|worker exited|cancelled after [a-z ]+)',docker(a.context,'logs',app))
    cookie=token=''
    def request(method,path,body=None,auth=True):
        headers={'Origin':'http://127.0.0.1:5173','Accept':'*/*'}
        if auth: headers.update({'Cookie':cookie,'X-CSRF-TOKEN':token})
        if body is not None: headers['Content-Type']='application/json'
        c=http.client.HTTPConnection('127.0.0.1',8080,timeout=90)
        try:
            c.request(method,path,json.dumps(body) if body is not None else None,headers)
            r=c.getresponse(); return r.status,r.read(),r.getheaders()
        finally: c.close()
    def data(r,allowed=(200,)):
        if r[0] not in allowed: raise RuntimeError('Setup HTTP '+str(r[0]))
        return json.loads(r[1])
    def cookies(r): return '; '.join(v.split(';',1)[0] for k,v in r[2] if k.lower()=='set-cookie')
    r=request('GET','/api/v1/auth/csrf',auth=False); token=data(r)['csrfToken']; cookie=cookies(r)
    email='export-'+uuid.uuid4().hex+'@example.invalid'; password=secrets.token_urlsafe(32)
    data(request('POST','/api/v1/auth/registrations',dict(email=email,password=password)),(200,202))
    sql(f"UPDATE app_user SET registration_status='ACTIVE',email_verified_at=now(),registration_expires_at=NULL WHERE email_normalized='{email}'")
    r=request('POST','/api/v1/auth/login',dict(email=email,password=password)); token=data(r)['csrfToken']; cookie=cookies(r)
    placements=[dict(placementId=str(uuid.uuid4()),partCode='unit',color='red',x=0,y=0,z=i,rotationCode='0') for i in range(2000)]
    saved=data(request('POST','/api/v1/brick/saved-configurations',
        dict(configuration=dict(studio='BRICK',catalogueVersion=1,placements=placements,inventory=[]))),(201,))
    path='/api/v1/projects/'+saved['projectId']+'/exports'
    body=json.dumps(dict(revisionId=saved['revisionId'],format='PDF')).encode()
    def begin():
        c=http.client.HTTPConnection('127.0.0.1',8080,timeout=90)
        c.request('POST',path,body,{'Origin':'http://127.0.0.1:5173','Cookie':cookie,'X-CSRF-TOKEN':token,
                                    'Content-Type':'application/json','Accept':'application/pdf'})
        return c
    def reset(c):
        if c.sock: c.sock.setsockopt(socket.SOL_SOCKET,socket.SO_LINGER,struct.pack('hh',1,0))
        c.close()
    def wait_for(predicate,seconds=20):
        end=time.monotonic()+seconds
        while time.monotonic()<end:
            current=events()
            if predicate(current): return current
            time.sleep(.05)
        raise RuntimeError('Lifecycle event timed out')
    def version(): return sql(f"SELECT current_version FROM project WHERE id='{uuid.UUID(saved['projectId'])}'")
    before=version(); initial=events(); clients=[begin(),begin()]
    try:
        started=wait_for(lambda e:sum('worker started' in v for v in e)>=sum('worker started' in v for v in initial)+2)
    finally:
        for c in clients: reset(c)
    finished=wait_for(lambda e:sum('worker exited' in v for v in e)>=sum('worker exited' in v for v in initial)+2)
    c=begin()
    try:
        response=c.getresponse(); partial=response.read(32); length=int(response.getheader('Content-Length') or 0)
        if response.status!=200 or not partial.startswith(b'%PDF') or length<=len(partial): raise RuntimeError('Partial PDF not established')
    finally: reset(c)
    prior=events(); c=begin()
    overlap=False
    try:
        observed=wait_for(lambda e:sum('worker started' in v for v in e)>sum('worker started' in v for v in prior))
        overlap=sum('worker started' in v for v in observed)>sum('worker exited' in v for v in observed)
        docker(a.context,'stop','--time','10',app)
    finally:
        c.close(); docker(a.context,'start',app)
    for _ in range(120):
        try:
            if request('GET','/api/v1/health/ready',auth=False)[0]==200: break
        except OSError: pass
        time.sleep(1)
    else: raise RuntimeError('Restart readiness failed')
    after=version()
    if before!=after: raise RuntimeError('Revision changed')
    reopened=request('GET','/api/v1/brick/saved-configurations/'+saved['projectId']+'/revisions/1')
    if reopened[0]!=200: raise RuntimeError('Revision reopen failed')
    recovery=request('POST',path,dict(revisionId=saved['revisionId'],format='PDF'))
    if recovery[0]!=200 or not recovery[1].startswith(b'%PDF'): raise RuntimeError('Export did not recover')
    tmp=docker(a.context,'exec',app,'sh','-c','find /tmp -maxdepth 2 -type f 2>/dev/null | wc -l')
    result=dict(concurrentDisconnectEvents=finished[len(initial):],startedBeforeReset=started[len(initial):],
      partialBytes=len(partial),contentLength=length,shutdownOverlapObserved=overlap,revisionBefore=before,
      revisionAfter=after,reopenStatus=reopened[0],recoveryStatus=recovery[0],tmpFilesAfterRestart=int(tmp),
      limitations=['Synchronous servlet generation cannot observe a client disconnect before response writing.',
      'Worker exit after disconnect establishes bounded completion, not cancellation propagation.',
      'The shutdown overlap observation is subject to scheduling; deterministic shutdown tests cover cancellation.'])
    with (out/'exports.json').open('x',encoding='utf-8') as f: json.dump(result,f,indent=2);f.write('\n')


if __name__=='__main__': main()
