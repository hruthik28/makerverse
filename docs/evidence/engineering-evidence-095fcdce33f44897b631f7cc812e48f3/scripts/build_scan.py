"""Build and scan uniquely tagged local images, then remove only those tags."""
import json
from pathlib import Path
import subprocess
import sys
import uuid

ROOT=Path(__file__).resolve().parents[2]
def main():
    context='desktop-linux'
    def docker(*args, **kwargs):
        return subprocess.run(['docker','--context',context,*args],text=True,encoding='utf-8',
                              errors='replace',capture_output=True,timeout=600,**kwargs)
    info=docker('context','inspect',context)
    if info.returncode or not json.loads(info.stdout)[0]['Endpoints']['docker']['Host'].startswith('npipe:////./pipe/docker'):
        raise RuntimeError('Local Docker Desktop context required')
    out=ROOT/'docs/evidence'/('engineering-images-'+uuid.uuid4().hex);out.mkdir()
    tags=[]
    try:
        for target in ('runtime','build'):
            tag=out.name+'-'+target+':local'
            if docker('image','inspect',tag).returncode==0: raise RuntimeError('Tag already exists')
            tags.append(tag)
            args=['build','--tag',tag]
            if target=='build': args+=['--target','build']
            result=docker(*args,str(ROOT/'backend'))
            (out/(target+'-build.log')).write_text(result.stdout+result.stderr,encoding='utf-8')
            if result.returncode: raise RuntimeError(target+' build failed')
            check=docker('run','--rm','--network','none','--read-only','--entrypoint','java',tag,'-version')
            (out/(target+'-java.log')).write_text(check.stdout+check.stderr,encoding='utf-8')
            if check.returncode: raise RuntimeError(target+' Java check failed')
            if target=='build':
                check=docker('run','--rm','--network','none','--read-only','--entrypoint','sh',tag,'-c',
                             'test -f /usr/share/maven/lib/guava-33.7.2-jre.jar && test ! -f /usr/share/maven/lib/guava-33.6.0-jre.jar')
                if check.returncode: raise RuntimeError('Patched Maven library missing')
            subprocess.run([sys.executable,'-B',str(ROOT/'ops/engineering-hardening/scan.py'),
                            '--image',tag,'--output',str(out/(target+'-scan'))],check=True,timeout=240)
    finally:
        for tag in tags:
            result=docker('image','rm',tag)
            if result.returncode: print('Tag cleanup failed: '+tag,file=sys.stderr)
        print(out,flush=True)

if __name__=='__main__': main()
