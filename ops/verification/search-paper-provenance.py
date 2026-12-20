"""Search available workspace files and archives for the recorded Paper source hash."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import tarfile
import zipfile

NAME = 'PaperProjectPersistencePostgresIntegrationTest.java'
EXPECTED = '3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65'
SKIP = {'.git', 'node_modules', 'target', 'graphify-out', '.venv', '__pycache__'}


def digest(stream):
    h = hashlib.sha256()
    for block in iter(lambda: stream.read(1024 * 1024), b''):
        h.update(block)
    return h.hexdigest()


def search(root, name=None, expected=None):
    wanted = name or NAME
    expected = expected or EXPECTED
    candidates, errors = [], []
    for directory, dirs, files in os.walk(root):
        dirs[:] = sorted(d for d in dirs if d not in SKIP)
        for filename in sorted(files):
            path = Path(directory) / filename
            relative = path.relative_to(root).as_posix()
            try:
                if filename == wanted:
                    with path.open('rb') as stream:
                        candidates.append({'path': relative, 'sha256': digest(stream)})
                elif filename.lower().endswith(('.zip', '.jar', '.tar', '.tar.gz', '.tgz')):
                    if zipfile.is_zipfile(path):
                        with zipfile.ZipFile(path) as archive:
                            for item in archive.infolist():
                                if Path(item.filename).name == wanted and not item.is_dir():
                                    with archive.open(item) as stream:
                                        candidates.append({'path': relative + '!' + item.filename, 'sha256': digest(stream)})
                    elif filename.lower().endswith(('.tar', '.tar.gz', '.tgz')):
                        with tarfile.open(path) as archive:
                            for item in archive:
                                if Path(item.name).name == wanted and item.isfile():
                                    with archive.extractfile(item) as stream:
                                        candidates.append({'path': relative + '!' + item.name, 'sha256': digest(stream)})
            except (OSError, ValueError, zipfile.BadZipFile, tarfile.TarError) as error:
                errors.append({'path': relative, 'error': str(error)})
    return {'expectedSha256': expected, 'candidates': candidates,
            'matches': [c for c in candidates if c['sha256'] == expected],
            'errors': errors, 'scope': 'Workspace files and archive members; excludes .git, node_modules, target, graphify-out, .venv and __pycache__. No Git operations.'}


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('root', nargs='?', default='.')
    args = parser.parse_args()
    print(json.dumps(search(Path(args.root).resolve()), indent=2))
