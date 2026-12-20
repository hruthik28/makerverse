"""Capture Docker Scout SARIF for an explicitly local image."""
import argparse
import datetime
import json
from pathlib import Path
import re
import subprocess

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--image',required=True)
    p.add_argument('--output',type=Path,required=True)
    a=p.parse_args()
    if not re.fullmatch(r'[a-zA-Z0-9][a-zA-Z0-9_./:@-]+',a.image):
        raise ValueError('Invalid local image reference')
    def run(args):
        return subprocess.run(['docker','--context','desktop-linux',*args],capture_output=True,
                              text=True,encoding='utf-8',errors='replace',timeout=180)
    inspect=run(['image','inspect','--format','{{.Id}}',a.image])
    if inspect.returncode: raise RuntimeError('Image is not available locally')
    scan=run(['scout','cves','--format','sarif','local://'+a.image])
    if scan.returncode: raise RuntimeError('Scout failed: '+scan.stderr[:500])
    data=json.loads(scan.stdout)
    a.output.mkdir(parents=True,exist_ok=False)
    (a.output/'scout.sarif.json').write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')
    (a.output/'metadata.json').write_text(json.dumps(dict(image=a.image,imageId=inspect.stdout.strip(),
        capturedAt=datetime.datetime.now(datetime.timezone.utc).isoformat(),
        scanner='Docker Scout',scope='local image with current Scout advisory data',
        scannerOutput=scan.stderr[:2000]),indent=2)+'\n',encoding='utf-8')

if __name__=='__main__': main()
