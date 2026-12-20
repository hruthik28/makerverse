"""Query OSV for the resolved Maven runtime tree. Public coordinates only are sent."""
import argparse
import datetime as dt
import json
from pathlib import Path
import re
import urllib.request

ROOT = Path(__file__).resolve().parents[2]


def parse_tree(text):
    result = {}
    for line in text.splitlines():
        m = re.search(r'([\w.-]+):([\w.-]+):jar:([^:\s]+):(compile|runtime)(?:\s|$)', line)
        if m:
            group, artifact, version, _ = m.groups()
            result[(group+':'+artifact, version)] = bool(re.match(r'^[+\\]- ', line))
    return result


def fetch(url, payload=None):
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request(url, data=data, headers={'Content-Type':'application/json', 'User-Agent':'makerverse-local-audit'})
    with urllib.request.urlopen(req, timeout=30) as response:
        return json.load(response)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    tree = (ROOT/'backend/target/technical-dependency-tree.txt').read_text(encoding='utf-8-sig')
    packages = parse_tree(tree)
    if not packages: raise RuntimeError('Empty runtime dependency tree')
    entries = [dict(name=n, version=v, direct=d) for (n,v),d in sorted(packages.items())]
    report = dict(database='OSV.dev', retrievedAt=dt.datetime.now(dt.timezone.utc).isoformat(), packages=entries,
                  scope='Maven runtime dependencies', findings=[], status='INCOMPLETE')
    try:
        queries = [dict(package=dict(name=e['name'],ecosystem='Maven'),version=e['version']) for e in entries]
        response = fetch('https://api.osv.dev/v1/querybatch', dict(queries=queries))
        if len(response['results']) != len(entries): raise ValueError('OSV result count mismatch')
        for entry, result in zip(entries, response['results']):
            for vuln in result.get('vulns', []):
                detail = fetch('https://api.osv.dev/v1/vulns/'+vuln['id'])
                report['findings'].append(dict(package=entry, id=detail['id'], modified=detail.get('modified'),
                    aliases=detail.get('aliases',[]), severity=detail.get('severity',[]),
                    databaseSpecific=detail.get('database_specific',{}), affected=detail.get('affected',[]),
                    references=detail.get('references',[])))
        report['status'] = 'QUERIED'
    except Exception as error:
        report['error'] = type(error).__name__ + ': ' + str(error)[:200]
    args.output.write_text(json.dumps(report, indent=2)+'\n', encoding='utf-8')
    print(f"{report['status']} packages={len(entries)} findings={len(report['findings'])}")


if __name__ == '__main__': main()
