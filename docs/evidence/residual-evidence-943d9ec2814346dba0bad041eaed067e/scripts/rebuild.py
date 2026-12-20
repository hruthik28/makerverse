"""Compare cached and clean local image builds, including application and package contents."""
import argparse
import json
from pathlib import Path
import subprocess
import uuid

ROOT=Path(__file__).resolve().parents[2]


def main():
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);a=p.parse_args()
    def docker(*args):
        return subprocess.run(['docker','--context','desktop-linux',*args],check=True,capture_output=True,
                              text=True,encoding='utf-8',errors='replace',timeout=900).stdout.strip()
    endpoint=json.loads(docker('context','inspect','desktop-linux'))[0]['Endpoints']['docker']['Host']
    if not endpoint.startswith('npipe:////./pipe/docker'): raise RuntimeError('Local Docker required')
    tags=[]; results=[]
    try:
        for clean in (False,True):
            tag='makerverse-residual-rebuild-'+uuid.uuid4().hex+':local'
            tags.append(tag)
            docker('build',*(['--no-cache'] if clean else []),'--tag',tag,str(ROOT/'backend'))
            jar=docker('run','--rm','--network','none','--read-only','--entrypoint','sha256sum',tag,'/app/app.jar').split()[0]
            packages=docker('run','--rm','--network','none','--read-only','--entrypoint','dpkg-query',tag,'-W','-f=${Package}=${Version}\n')
            image=json.loads(docker('image','inspect',tag))[0]['Id']
            results.append(dict(clean=clean,imageId=image,jarSha256=jar,packages=sorted(packages.splitlines())))
        with a.output.open('x',encoding='utf-8') as f:
            json.dump(dict(builds=results,jarMatches=results[0]['jarSha256']==results[1]['jarSha256'],
                           packagesMatch=results[0]['packages']==results[1]['packages']),f,indent=2);f.write('\n')
    finally:
        for tag in tags:
            subprocess.run(['docker','--context','desktop-linux','image','rm',tag],capture_output=True,timeout=120)


if __name__=='__main__': main()
