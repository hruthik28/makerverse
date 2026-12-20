"""Join Scout advisories to the final image's installed packages and exposure review."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[2]
SURFACES = {
    'wget': ('Command-line HTTP/FTP client', 'The Java entrypoint does not invoke wget. Crafted URLs or FTP servers require a separate invocation.'),
    'curl': ('Command-line HTTP client and libcurl', 'No application curl invocation was found. Review native consumers and credential-bearing URLs before deployment.'),
    'shadow': ('Account management tools and subordinate IDs', 'The image runs as a numeric non-root UID. No account administration endpoint is exposed.'),
    'systemd': ('System services and logging utilities', 'The container starts Java directly. No systemd init or journald service is started.'),
    'gcc-12': ('Compiler support utilities', 'The runtime starts a JRE. The reported demangling path requires a separate tool invocation.'),
    'pcre2': ('Regular expression library and test utility', 'The reported pcre2test input path is not used by the application. Native consumers require separate review.'),
    'dash': ('System shell', 'Java is the entrypoint. Shell execution would require an additional command invocation; local misuse remains possible.'),
    'libtirpc': ('SunRPC native library', 'No RPC service is configured in the application. Native consumers and deployment additions remain unverified.'),
    'rtmpdump': ('RTMP client library', 'No RTMP endpoint or client was found in application code.'),
    'openssl': ('Native TLS and cryptographic library', 'Application TLS uses the JVM provider unless native integration is introduced. Check native consumers. No DTLS listener is configured.'),
    'glibc': ('C runtime used by the JVM and utilities', 'Loaded by native processes. The advisory-specific conversion, regex or message-catalog path needs input and configuration review.'),
    'krb5': ('Kerberos libraries and utilities', 'No KDC, kadmind or Kerberos login is configured in the application. Native library use remains possible.'),
    'perl': ('Perl interpreter and modules', 'No application Perl invocation was found. Local package maintenance or an added command could invoke affected modules.'),
    'gnutls28': ('Native TLS library', 'No GnuTLS application integration was found. Native consumers and certificate processing need separate review.'),
    'dpkg': ('Package management utilities', 'No package installation or source unpacking occurs in the Java entrypoint.'),
    'expat': ('Native XML parser', 'No direct native Expat invocation was found. Review native consumers before accepting untrusted XML.'),
}


def main():
    p=argparse.ArgumentParser(); p.add_argument('--sarif',type=Path,required=True); p.add_argument('--output',type=Path,required=True)
    a=p.parse_args(); context='desktop-linux'
    def docker(*args):
        return subprocess.run(['docker','--context',context,*args],check=True,capture_output=True,text=True,
                              encoding='utf-8',errors='replace',timeout=600).stdout
    endpoint=json.loads(docker('context','inspect',context))[0]['Endpoints']['docker']['Host']
    if not endpoint.startswith('npipe:////./pipe/docker'): raise RuntimeError('Local Docker required')
    tag='makerverse-residual-runtime-'+uuid.uuid4().hex+':local'
    docker('build','--tag',tag,str(ROOT/'backend'))
    try:
        installed=docker('run','--rm','--network','none','--read-only','--entrypoint','dpkg-query',tag,
                         '-W','-f=${Package}\t${source:Package}\t${Version}\t${db:Status-Status}\n')
        packages={}
        for line in installed.splitlines():
            fields=line.split('\t')
            if len(fields)==4 and fields[3]=='installed':
                packages.setdefault(fields[1] or fields[0],[]).append(dict(binary=fields[0],version=fields[2]))
        entry=json.loads(docker('image','inspect',tag))[0]['Config']['Entrypoint']
        run=json.loads(a.sarif.read_text(encoding='utf-8'))['runs'][0]
        rules={r['id']:r for r in run['tool']['driver']['rules']}; findings=[]
        for result in run['results']:
            rule=rules[result['ruleId']]; props=rule['properties']; purl=props['purls'][0]
            name=re.search(r'/([^/@]+)@',purl).group(1)
            surface,review=SURFACES[name]
            findings.append(dict(id=result['ruleId'],package=purl,installedBinaries=packages.get(name,[]),
                packagePresent=name in packages,severity=props['tags'][0],fixedVersion=props.get('fixed_version'),
                advisory=rule.get('helpUri'),distributorAdvisory='https://ubuntu.com/security/'+result['ruleId'],
                advisoryStatus=('Rejected candidate according to Ubuntu; retained as scanner output' if result['ruleId']=='CVE-2026-95209' else 'Scanner reported'),
                description=({'CVE-2026-111951':'curl command-line output filename handling. See https://curl.se/docs/CVE-2026-111951.html',
                              'CVE-2026-125700':'libcurl MIME header lifetime when duplicating a handle after SMTP or IMAP. See https://curl.se/docs/CVE-2026-125700.html',
                              'CVE-2026-141999':'Scanner supplied no description. Consult the distributor advisory before deployment.'}
                             .get(result['ruleId'],rule.get('help',{}).get('text'))),
                scannerLocations=[v['physicalLocation']['artifactLocation']['uri'] for v in result.get('locations',[])],
                surface=surface,reachability=review,exploitability='Not demonstrated in the local Java application',
                remediation=('Evaluate distributor update '+props['fixed_version']+' in a pinned base and rescan'
                             if props.get('fixed_version') not in (None,'not fixed') else
                             'Monitor distributor advisory and updated pinned base; reassess exposure on deployment')))
        with a.output.open('x',encoding='utf-8') as f:
            json.dump(dict(entrypoint=entry,findings=findings,limits='Package presence verified. Native call reachability and target exposure are unproven.'),f,indent=2);f.write('\n')
    finally: docker('image','rm',tag)


if __name__=='__main__': main()
