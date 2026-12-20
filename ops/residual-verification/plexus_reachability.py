"""Inspect resolved plugin JAR bytecode for direct references to Plexus Expand."""
import argparse
import json
from pathlib import Path
import re
import zipfile


def main():
    p=argparse.ArgumentParser();p.add_argument('--trace',type=Path,required=True);p.add_argument('--output',type=Path,required=True)
    a=p.parse_args(); trace=json.loads(a.trace.read_text(encoding='utf-8'))['trace']
    realm=None; artifacts={}
    for line in trace:
        if 'Created new class realm plugin>' in line: realm=line.split('plugin>')[-1].strip()
        match=re.search(r'Included: ([\w.-]+):([\w.-]+):jar:([^: ]+)',line)
        if match and realm:
            group,name,version=match.groups()
            artifacts.setdefault((group,name,version),set()).add(realm)
    root=Path.home()/'.m2/repository'; findings=[]
    for (group,name,version),realms in sorted(artifacts.items()):
        if group=='org.codehaus.plexus' and name=='plexus-utils': continue
        jar=root/group.replace('.','/')/name/version/(name+'-'+version+'.jar')
        refs=[]
        if jar.is_file():
            with zipfile.ZipFile(jar) as z:
                for entry in z.namelist():
                    if entry.endswith('.class'):
                        data=z.read(entry)
                        if b'org/codehaus/plexus/util/Expand' in data: refs.append(entry)
        findings.append(dict(artifact=f'{group}:{name}:{version}',realms=sorted(realms),
                             localJarAvailable=jar.is_file(),expandReferences=refs))
    with a.output.open('x',encoding='utf-8') as f:
        json.dump(dict(artifacts=findings,limits='Direct bytecode references only. Reflection and indirect calls are not ruled out. Local Maven Central artifacts inspected.'),f,indent=2);f.write('\n')


if __name__=='__main__': main()
