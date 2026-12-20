"""Compare local API, PostgreSQL and export metrics from matched runs."""
import argparse
import json
from pathlib import Path
from statistics import median

def metrics(path,kind):
    data=json.loads(Path(path).read_text(encoding='utf-8-sig'))
    if kind=='api':
        if data['scope']!='local-disposable': raise ValueError('Local API results required')
        return data['scope'],{r['name']:r['latencyMs']['p95'] for r in data['api'] if not r.get('skipped')}
    if kind=='database':
        if data['scope']!='disposable-only': raise ValueError('Disposable database results required')
        return (data['scope'],data['fixtureRows'],data['ownerRows']),{
            k+'/'+variant:median(p['Execution Time'] for p in plans)
            for k,groups in data['plans'].items() for variant,plans in groups.items()}
    if kind=='exports':
        if data['scope']!='local-disposable': raise ValueError('Local export results required')
        return data['scope'],{f'{fmt}/{mode}':v['metrics'][mode+'Ms']['median']
                              for fmt,v in data['formats'].items() for mode in ('sequential','concurrent')}
    raise ValueError('Unknown workload')

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--kind',choices=['api','database','exports'],required=True)
    p.add_argument('--before',nargs='+',required=True);p.add_argument('--after',nargs='+',required=True)
    p.add_argument('--enforce',action='store_true');p.add_argument('--tolerance',type=float,default=.25)
    a=p.parse_args()
    if a.tolerance<0 or (a.enforce and min(len(a.before),len(a.after))<3):
        p.error('Enforcement requires at least three runs per side and a nonnegative tolerance')
    runs=[metrics(f,a.kind) for f in a.before+a.after]
    identity,first=runs[0]
    if not first or any(i!=identity or set(m)!=set(first) for i,m in runs):
        raise ValueError('Incompatible workloads')
    cut=len(a.before);rows=[]
    for key in sorted(first):
        before=median(m[key] for _,m in runs[:cut]);after=median(m[key] for _,m in runs[cut:])
        rows.append(dict(metric=key,beforeMs=before,afterMs=after,relativeChange=(after-before)/before if before>0 else None))
    print(json.dumps(dict(advisory=not a.enforce,results=rows),indent=2))
    if a.enforce and any(r['relativeChange'] is not None and r['relativeChange']>a.tolerance for r in rows):
        raise SystemExit(1)
if __name__=='__main__': main()
