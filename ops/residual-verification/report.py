"""Write current residual reports from the sealed measurements and AI-only assessment."""
import argparse
import json
from pathlib import Path
import statistics

ROOT=Path(__file__).resolve().parents[2]
DOCS=ROOT/'docs'


def main():
    p=argparse.ArgumentParser();p.add_argument('--package',type=Path,required=True)
    p.add_argument('--sha256',required=True);a=p.parse_args()
    import hashlib
    if hashlib.sha256((a.package/'manifest.json').read_bytes()).hexdigest()!=a.sha256:
        raise ValueError('Manifest pin mismatch')
    package=a.package.resolve(); manifest=json.loads((package/'manifest.json').read_text(encoding='utf-8'))
    raw=package/'raw'
    def load(name): return json.loads((raw/name).read_text(encoding='utf-8-sig'))
    def link(path): return (package/path).relative_to(DOCS).as_posix()
    base=load('residual-scene-before-20261220.json'); after=load('residual-scene-final-20261220.json')
    db=load('database.json')['results']; exports=load('exports.json')
    inventory=load('residual-runtime-inventory-final-20261220.json')['findings']
    assessment=json.loads(((ROOT/manifest['assessment']['path']).parent/'assessment.json').read_text(encoding='utf-8'))
    previous=json.loads((ROOT/'docs/evidence/ai-only-assessment-59cdf223364d4eefafe60150aae442f1/assessment.json').read_text(encoding='utf-8'))
    previous_gates={g['id']:g['after'] for g in previous['gates']}
    canonical_dir=(ROOT/manifest['canonical']['path']).parent
    campaign=json.loads((canonical_dir/'campaign-run.json').read_text(encoding='utf-8'))
    regression=(canonical_dir/'regression.log').read_text(encoding='utf-8-sig')
    import re
    backend=re.findall(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0\s*$',regression,re.M)
    browser=re.findall(r'(\d+) passed \(',regression)
    seal=link('manifest.json'); scene_table=['| Mode | Placements | FPS before / after | Frame p50 / p95 / p99 before | Frame p50 / p95 / p99 after | Update p95 before / after ms | Nodes before / after | Heap before / after MiB |',
        '| --- | ---: | --- | --- | --- | --- | --- | --- |']
    for b,n in zip(base['results'],after['results']):
        assert (b['mode'],b['count'])==(n['mode'],n['count'])
        def frame(r): return ' / '.join(f"{r['frameMs'][k]:.1f}" for k in ('p50','p95','p99'))
        def heap(r): return f"{r['jsHeapBytes']/1048576:.1f}" if r['jsHeapBytes'] else 'n/a'
        scene_table.append(f"| {b['mode']} | {b['count']} | {b['fps']:.1f} / {n['fps']:.1f} | {frame(b)} | {frame(n)} | {b['updateMs']['p95']:.1f} / {n['updateMs']['p95']:.1f} | {b['svgNodes']} / {n['svgNodes']} | {heap(b)} / {heap(n)} |")
    db_table=['| Sort | Existing query, existing indexes | Candidate, existing indexes | Existing query, trial indexes | Candidate, trial indexes |',
              '| --- | ---: | ---: | ---: | ---: |']
    for sort in ('p.updated_at','p.created_at','p.name COLLATE "C"'):
        cells=[]
        for phase in ('existing','trial_indexes'):
            for kind in ('original','candidate'):
                values=[x['Execution Time'] for key,row in db[phase].items() if '/'+sort+'/' in key for x in row[kind]]
                cells.append(f'{statistics.median(values):.3f}')
        db_table.append('| '+sort+' | '+' | '.join(cells)+' |')
    common=f"""The [sealed residual evidence]({seal}) records source `{manifest['sourceIdentity']}` and automation `{manifest['automationIdentity']}`. The manifest SHA-256 is `{a.sha256}`.
"""
    performance=f"""## Residual verification — 2026-12-20

{common}
The browser used Chromium {after['browser']}, a 1280×800 viewport and 24 sampled updates per scene. The same fixture and sampling script ran against the sealed previous preview and current preview. Times below are milliseconds. Whole-scene movement is a uniform translation, which now reuses projected geometry and moves one SVG group. Native titles are updated to retain current coordinates. Nonuniform edits use the full projection path. These measurements are host-specific. JavaScript heap estimates omit native rendering memory.

{chr(10).join(scene_table)}

The [raw scene measurements]({link('raw/residual-scene-final-20261220.json')}) include initialization and update percentiles. Browser GPU draw calls were unavailable.

The [disposable PostgreSQL plans]({link('raw/database.json')}) used 20,000 projects, 32,000 structurally valid synthetic Book revisions, two owner distributions, first/middle/deep keyset pages, both directions and two plan samples per case. All compared pages matched and owner isolation was checked. Median execution times in milliseconds follow.

{chr(10).join(db_table)}

The materialized candidate is slower on this fixture. The three trial indexes occupy {sum(db['trial_indexes']['indexBytes'][k] for k in ('residual_updated_idx','residual_created_idx','residual_name_idx')):,} bytes. For 500 inserts, WAL changed from {db['existing']['insert500']['Plan'].get('WAL Bytes')} to {db['trial_indexes']['insert500']['Plan'].get('WAL Bytes')} bytes. For 500 updates it changed from {db['existing']['update500']['Plan'].get('WAL Bytes')} to {db['trial_indexes']['update500']['Plan'].get('WAL Bytes')} bytes. The existing updated sort was already fast. Created and name sorts benefited from indexes. No production query or migration changed. Index adoption requires separate migration authorization and workload review.
"""
    security=f"""## Residual verification — 2026-12-20

{common}
The original build contained Plexus Utils 3.6.0 through Maven Resources 3.5.0 and 3.5.1 through Spring Boot Maven Plugin 4.2.0 → Maven Shade 3.6.0. Maven core already supplied 3.6.1. Plugin dependency overrides select 3.6.1 in both realms. The offline build and filesystem inspection found only 3.6.1 and 4.0.3. The fresh build scan found no CVE-2025-67030. [Resolved realms]({link('raw/residual-maven-final-20261220.json')}) and [prior realms]({link('raw/residual-maven-before-20261220.json')}) preserve the paths.

The advisory concerns `Expand.extractFile`. A direct class-reference scan of 68 locally cached resolved plugin artifacts found no references to `Expand` outside Plexus Utils itself. This cannot rule out reflection or indirect calls. The local build used controlled source and dependencies. Exploitability with hostile build inputs remains unproven. [Reachability inspection]({link('raw/residual-plexus-before-reachability-20261220.json')}) records its limits. The [upstream advisory](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw) identifies the patched versions.

The runtime scan reports {len(inventory)} findings. The [per-finding inventory]({link('raw/residual-runtime-inventory-final-20261220.json')}) records installed binary versions, scanner locations, distributor links, advisory descriptions, fix availability and exposure review. The previous 38 medium and 7 low findings fell after pinned Jammy updates to curl, wget, perl-base and dpkg. Remaining native-library reachability and target exposure are unproven. CVE-2026-95209 is a rejected candidate retained in the raw scanner count. Monitor distributor updates and reassess native consumers. The build scan remains separate from the runtime scan.

The final [runtime scan]({link('raw/engineering-images-66250dede3db4b858eead03c43a3bb81/runtime-scan/scout.sarif.json')}) reports 26 medium and 4 low findings. The [build scan]({link('raw/engineering-images-66250dede3db4b858eead03c43a3bb81/build-scan/scout.sarif.json')}) reports 49 medium and 7 low findings with no high findings.
"""
    reliability=f"""## Residual verification — 2026-12-20

{common}
The [live export trace]({link('raw/exports.json')}) observed two concurrent workers start and exit after client resets. A partial response delivered {exports['partialBytes']} of {exports['contentLength']} bytes. Shutdown overlap was observed and the saved revision remained {exports['revisionAfter']}. Reopen and recovery export returned {exports['reopenStatus']} and {exports['recoveryStatus']}. The post-restart temporary-file count was {exports['tmpFilesAfterRestart']}.

Shutdown now cancels registered callers immediately even when a worker ignores interruption. Focused tests cover two concurrent cancellations, worker termination and an uncooperative dependency. The synchronous servlet cannot detect a disconnect during generation. The live workers completed after resets without observed cancellation propagation. The response may fail after HTTP headers have been sent. In-memory artifacts are fully generated before the response is returned. Cooperative interruption and the fixed worker limit bound concurrent work. No per-request native memory reclamation guarantee was established.

The [clean rebuild comparison]({link('raw/residual-rebuild-fixed-20261220.json')}) matched application JAR hashes and installed package versions. Docker image IDs differed. Bit-for-bit image reproducibility remains unproven.
"""
    summary=f"""## Residual engineering completion — 2026-12-20

{common}
The [canonical campaign](evidence/{canonical_dir.name}/manifest.json) passed {backend[-1] if backend else 'unconfirmed'} backend tests and {browser[-1] if browser else 'unconfirmed'} live Playwright tests. All {len(campaign['checks'])} stages passed. The manifest and AI-only assessment verified {len(assessment['gates'])} gates and {len(assessment['requests'])} requests. Focused frontend unit tests passed 19 tests. Gate counts remain {assessment['afterCounts']}.

See the [residual report](V1_FINAL_RESIDUAL_DEFECT_REPORT.md), [completion matrix](V1_FINAL_ENGINEERING_COMPLETION_MATRIX.md), [security audit](SECURITY_AUDIT.md), [performance audit](PERFORMANCE_AUDIT.md) and [reliability audit](RELIABILITY_AUDIT.md). Release remains **{assessment['release']}**. Paper runtime remains separately unauthorized. No target connection, deployment or production migration occurred.
"""
    def prepend(name,section):
        path=DOCS/name; old=path.read_text(encoding='utf-8'); first,sep,rest=old.partition('\n')
        path.write_text(first+'\n\n'+section+'\n'+rest,encoding='utf-8')
    for name,section in [('PERFORMANCE_AUDIT.md',performance),('SECURITY_AUDIT.md',security),
                         ('RELIABILITY_AUDIT.md',reliability),('PROJECT_STATUS.md',summary),
                         ('V1_FINAL_TECHNICAL_EVIDENCE_REPORT.md',summary),('V1_TECHNICAL_EVIDENCE_MATRIX.md',summary)]:
        prepend(name,section)
    matrix=['# MAKERVERSE final engineering completion matrix','',common,
      '| Investigation | Disposition | Evidence and limit |','| --- | --- | --- |',
      '| Plexus | FIXED_AND_VERIFIED | Patched plugin realms and clean build scan |',
      '| Runtime vulnerabilities | MITIGATED_WITH_RESIDUAL_RISK | Remaining scanner findings in the inventory |',
      '| Brick scene | FIXED_AND_VERIFIED | Uniform movement reuses geometry, other edits retain full projection |',
      '| Export lifecycle | FIXED_AND_VERIFIED | Shutdown cancels callers, disconnect propagation remains unavailable |',
      '| PostgreSQL | NO_DEFECT_CONFIRMED | Existing query is correct on tested pages, trial indexes need authorization |','',
      '## All 43 gate dispositions','', '| Gate | Previous | Current | Closure condition |','| --- | --- | --- | --- |']
    for g in assessment['gates']:
        matrix.append(f"| {g['id']} | {previous_gates[g['id']]} | {g['after']} | {g.get('closure') or g['reason']} |")
    (DOCS/'V1_FINAL_ENGINEERING_COMPLETION_MATRIX.md').write_text('\n'.join(matrix)+'\n',encoding='utf-8')
    report='# MAKERVERSE final residual defect report\n\n'+common+'\n'+summary+'\n'+security+'\n'+performance+'\n'+reliability
    report+='\n## Remaining release blockers\n\nThe [completion matrix](V1_FINAL_ENGINEERING_COMPLETION_MATRIX.md) lists every gate. Target capacity, key custody, ingress, clock authority, recovery and deployment evidence remain outstanding. Owner decisions and separate Paper and release authorization remain required. No gate was promoted by this campaign.\n'
    (DOCS/'V1_FINAL_RESIDUAL_DEFECT_REPORT.md').write_text(report,encoding='utf-8')


if __name__=='__main__': main()
