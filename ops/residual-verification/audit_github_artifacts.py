"""Search available GitHub Actions archives for pinned historical bytes without extracting."""
import argparse
import datetime as dt
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import time
import urllib.error
import urllib.request
from urllib.parse import urlsplit
import zipfile

from audit_historical_references import ROOT, MATRIX, retained, digest

API = 'https://api.github.com/repos/hruthik28/makerverse'
MAX_ARCHIVE = 64 * 1024**2


def open_retry(request, opener=None):
    for attempt in range(4):
        try:
            return (opener.open if opener else urllib.request.urlopen)(request, timeout=40)
        except urllib.error.HTTPError as error:
            if error.code < 500 or attempt == 3:
                raise
        except (urllib.error.URLError, TimeoutError):
            if attempt == 3:
                raise
        time.sleep(2 ** attempt)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def download_location(location):
    parsed = urlsplit(location)
    if (parsed.scheme != 'https' or parsed.username or parsed.password or parsed.port not in (None, 443) or
            parsed.fragment or not parsed.hostname or
            not (parsed.hostname.endswith('.blob.core.windows.net') or
                 parsed.hostname.endswith('.actions.githubusercontent.com') or
                 parsed.hostname == 'objects.githubusercontent.com')):
        raise ValueError('Unexpected artifact download destination')
    return location


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--retained-root', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    matrix = json.loads((ROOT / MATRIX).read_bytes())
    wanted = {}
    for ref in matrix['references']:
        anchors, members = retained(ref, args.retained_root.resolve())
        for sha in set(anchors.values()) | set(members):
            wanted.setdefault(sha, set()).add(ref['target'])
    credential = subprocess.run(['git', 'credential', 'fill'], input='protocol=https\nhost=github.com\n\n',
        capture_output=True, text=True, check=True, env=dict(os.environ, GIT_TERMINAL_PROMPT='0', GCM_INTERACTIVE='Never'))
    fields = dict(line.split('=', 1) for line in credential.stdout.splitlines() if '=' in line)
    headers = {'Authorization': 'Bearer ' + fields['password'], 'User-Agent': 'makerverse-codex',
               'Accept': 'application/vnd.github+json'}

    def get(path):
        with open_retry(urllib.request.Request(API + path, headers=headers), opener) as response:
            return json.load(response)

    def pages(path, key=None):
        result = []
        for page in range(1, 1001):
            data = get(path + ('&' if '?' in path else '?') + 'per_page=100&page=' + str(page))
            items = data[key] if key else data
            result.extend(items)
            if len(items) < 100:
                return result
        raise ValueError('GitHub pagination limit exceeded')

    opener = urllib.request.build_opener(NoRedirect)

    def archive(item):
        req = urllib.request.Request(API + '/actions/artifacts/' + str(item['id']) + '/zip', headers=headers)
        try:
            response = open_retry(req, opener)
        except urllib.error.HTTPError as error:
            if error.code != 302:
                raise
            # Signed download URLs receive no GitHub authorization header.
            location = download_location(error.headers['Location'])
            response = open_retry(urllib.request.Request(location,
                headers={'User-Agent': 'makerverse-codex'}), opener)
        with response:
            data = response.read(MAX_ARCHIVE + 1)
        if len(data) > MAX_ARCHIVE or 'sha256:' + digest(data) != item['digest']:
            raise ValueError('Archive size or digest mismatch')
        return data

    artifacts = pages('/actions/artifacts', 'artifacts')
    releases = pages('/releases')
    runs = get('/actions/runs?per_page=1')['total_count']
    rows = []
    for item in artifacts:
        row = dict(id=item['id'], name=item['name'], digest=item.get('digest'), expired=item['expired'])
        if item['expired'] or item['size_in_bytes'] > MAX_ARCHIVE or not item.get('digest'):
            row['disposition'] = 'UNAVAILABLE_OR_OUTSIDE_SIZE_LIMIT'
        else:
            matches = set()
            with zipfile.ZipFile(io.BytesIO(archive(item))) as z:
                if sum(i.file_size for i in z.infolist()) > 512 * 1024**2:
                    raise ValueError('Archive expanded size exceeds limit')
                for info in z.infolist():
                    if info.is_dir():
                        continue
                    if info.file_size > MAX_ARCHIVE:
                        raise ValueError('Archive member exceeds size limit')
                    sha = digest(z.read(info))
                    if sha in wanted:
                        matches.add(sha)
            row.update(disposition='SEARCHED', matchingHashes=sorted(matches))
        rows.append(row)
    result = dict(schemaVersion=1, scope='github-historical-artifact-search',
                  observedAt=dt.datetime.now(dt.timezone.utc).isoformat(), workflowRunCount=runs,
                  releaseCount=len(releases), releaseAssetCount=sum(len(r['assets']) for r in releases),
                  artifacts=rows, limitations=[
                      'Only currently retained Actions artifacts and published release assets are discoverable.',
                      'Archive member hashes establish byte identity and cannot establish execution custody.',
                  ])
    args.output.write_bytes((json.dumps(result, indent=2) + '\n').encode())
    print('Actions artifacts searched:', sum(r['disposition'] == 'SEARCHED' for r in rows),
          'Releases:', len(releases))


if __name__ == '__main__':
    main()
