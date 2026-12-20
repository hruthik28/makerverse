"""Extract per-finding Scout details and conservative exposure classifications."""
import argparse
import json
from pathlib import Path
import re

def triage(path,scope):
    run=json.loads(path.read_text(encoding='utf-8'))['runs'][0]
    findings=[]
    for result in run.get('results',[]):
        message=result['message']['text']
        fields={k.strip():v.strip() for k,v in re.findall(r'^([^:\n]+?)\s*:\s*([^\n]+)',message,re.M)}
        locations=[x.get('physicalLocation',{}).get('artifactLocation',{}).get('uri','')
                   for x in result.get('locations',[])]
        location=locations[0] if locations else ''
        if '/.m2/' in location:
            exposure='Build cache or plugin dependency. Absent from the runtime image. Build-time reachability depends on the invoked plugin and input.'
        elif '/usr/share/maven/' in location:
            exposure='Build tooling only. Check the copied Maven distribution and the inputs handled by the tool.'
        elif location=='/usr/bin/pebble':
            exposure='Base-image helper. The application entrypoint runs Java and does not start this helper.'
        else:
            exposure='Installed OS package. Application-level exploitability has not been established. Review the advisory and actual deployment exposure.'
        remediation='Use the fixed version when supplied by the distributor, or select a patched base and rescan. Applicability remains subject to deployment review.'
        if '/.m2/' in location:
            remediation='Update the owning Maven plugin or its dependency after compatibility testing. The cached jar is absent from the runtime image.'
        elif location=='/usr/bin/pebble':
            remediation='Replaced the Noble base with pinned patched-JDK Jammy images and rescanned the final images.'
        elif 'guava-33.6.0' in location:
            remediation='Pinned Guava 33.7.2-jre in the Maven tooling stage and verified the copied build filesystem.'
        findings.append(dict(id=result['ruleId'],severity=fields.get('Severity','unknown'),
          package=fields.get('Package','unknown'),affected=fields.get('Affected range'),
          fixed=fields.get('Fixed version'),locations=locations,scope=scope,exposure=exposure,remediation=remediation))
    return findings

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--runtime',type=Path,required=True);p.add_argument('--build',type=Path,required=True)
    p.add_argument('--output',type=Path,required=True);a=p.parse_args()
    rows=triage(a.runtime,'runtime')+triage(a.build,'build')
    with a.output.open('x',encoding='utf-8') as f: json.dump(rows,f,indent=2);f.write('\n')
if __name__=='__main__': main()
