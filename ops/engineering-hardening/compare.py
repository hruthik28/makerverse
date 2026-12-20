"""Compare repeated scene runs by median per-case frame p95. Enforcement is opt-in."""
import argparse
import json
from pathlib import Path
from statistics import median

def read(paths):
    runs=[json.loads(Path(p).read_text(encoding='utf-8-sig')) for p in paths]
    if not runs: raise ValueError('At least one run required')
    identity=lambda r: (r['browser'],r['viewport'],r['headless'],r['samplesPerScene'])
    if any(identity(r)!=identity(runs[0]) for r in runs): raise ValueError('Incompatible environments')
    cases=[{(x['mode'],x['count']):x['frameMs']['p95'] for x in r['results']} for r in runs]
    if any(set(c)!=set(cases[0]) for c in cases): raise ValueError('Incompatible cases')
    return identity(runs[0]),{k:median(c[k] for c in cases) for k in cases[0]}

def compare(before,after):
    env_a,a=read(before); env_b,b=read(after)
    if env_a!=env_b or set(a)!=set(b): raise ValueError('Incompatible runs')
    return [dict(mode=k[0],count=k[1],baselineP95=a[k],candidateP95=b[k],
                 relativeChange=(b[k]-a[k])/a[k] if a[k]>0 else None) for k in sorted(a)]

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--before',nargs='+',required=True);p.add_argument('--after',nargs='+',required=True)
    p.add_argument('--enforce',action='store_true');p.add_argument('--tolerance',type=float,default=.25)
    a=p.parse_args()
    if a.tolerance<0: p.error('Tolerance must be nonnegative')
    if a.enforce and min(len(a.before),len(a.after))<3: p.error('Enforcement requires three runs per side')
    rows=compare(a.before,a.after)
    print(json.dumps(dict(advisory=not a.enforce,results=rows),indent=2))
    if a.enforce and any(r['relativeChange'] is not None and r['relativeChange']>a.tolerance for r in rows):
        raise SystemExit(1)

if __name__=='__main__': main()
