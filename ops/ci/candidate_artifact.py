"""Select and verify the publication artifact from the successful publish job."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'go-campaign'))
from github_hosted_binding import timestamp


def select(run, jobs, listing):
    if jobs['total_count'] != len(jobs['jobs']) or listing['total_count'] != len(listing['artifacts']):
        raise ValueError('Incomplete candidate metadata')
    publish = [j for j in jobs['jobs'] if j.get('name') == 'publish']
    if (len(publish) != 1 or publish[0].get('conclusion') != 'success'
            or publish[0].get('run_attempt') != run['run_attempt']):
        raise ValueError('Successful publication attempt required')
    start, end = timestamp(publish[0]['started_at']), timestamp(publish[0]['completed_at'])
    matches = [a for a in listing['artifacts'] if a.get('name') == 'candidate-security-evidence'
               and start <= timestamp(a['created_at']) <= end]
    if len(matches) != 1:
        raise ValueError('Ambiguous publication artifact')
    item = matches[0]
    if (item['expired'] or str(item['workflow_run']['id']) != str(run['id'])
            or item['workflow_run']['head_sha'] != run['head_sha']
            or not re.fullmatch(r'sha256:[0-9a-f]{64}', item.get('digest', ''))):
        raise ValueError('Candidate artifact identity mismatch')
    return item


def unpack(item, raw, output):
    if 'sha256:' + hashlib.sha256(raw).hexdigest() != item['digest']:
        raise ValueError('Candidate archive digest mismatch')
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        entries = archive.infolist()
        if (len(entries) != 2 or {e.filename for e in entries} != {'manifest.json', 'image.json'}
                or any(e.file_size > 1024 * 1024 for e in entries)):
            raise ValueError('Unexpected candidate archive inventory')
        files = {e.filename: archive.read(e) for e in entries}
    output.mkdir(parents=True, exist_ok=False)
    for name, data in files.items():
        (output / name).write_bytes(data)


def main():
    p = argparse.ArgumentParser()
    for name in ('run', 'jobs', 'listing', 'output'):
        p.add_argument('--' + name, required=True, type=Path)
    p.add_argument('--repository', required=True)
    args = p.parse_args()
    run, jobs, listing = (json.loads(path.read_bytes()) for path in (args.run, args.jobs, args.listing))
    if not re.fullmatch(r'[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+', args.repository):
        raise ValueError('Invalid repository')
    item = select(run, jobs, listing)
    raw = subprocess.check_output(['gh', 'api', f"repos/{args.repository}/actions/artifacts/{int(item['id'])}/zip"])
    unpack(item, raw, args.output)


if __name__ == '__main__':
    main()
