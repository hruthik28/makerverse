"""Search available Git objects for the exact historical Paper SHA-256 without writes."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[2]
EXPECTED = '3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65'
SOURCE = 'backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java'


def run(command):
    result = subprocess.run(command, cwd=ROOT, capture_output=True, check=False)
    return result.returncode, result.stdout


def search():
    commands = []
    for command in (['git', 'rev-list', '--all', '--count'],
                    ['git', 'for-each-ref', '--format=%(objectname) %(objecttype)'],
                    ['git', 'rev-parse', '--verify', 'HEAD']):
        code, output = run(command)
        commands.append(dict(command=command, exitCode=code))
        if command[1] == 'for-each-ref':
            refs = [line.split() for line in output.decode('ascii').splitlines()] if code == 0 else []
        elif command[1] == 'rev-list':
            commits = int(output.strip()) if code == 0 else None
    command = ['git', 'cat-file', '--batch-all-objects', '--batch']
    process = subprocess.Popen(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    counts, matches = {}, []
    try:
        while header := process.stdout.readline():
            oid, kind, size = header.decode('ascii').strip().split()
            size = int(size)
            counts[kind] = counts.get(kind, 0) + 1
            digest = hashlib.sha256()
            remaining = size
            while remaining:
                block = process.stdout.read(min(1024 * 1024, remaining))
                if not block:
                    raise ValueError('Truncated Git object')
                if kind == 'blob':
                    digest.update(block)
                remaining -= len(block)
            if process.stdout.read(1) != b'\n':
                raise ValueError('Invalid Git object framing')
            if kind == 'blob' and digest.hexdigest() == EXPECTED:
                matches.append(dict(objectId=oid, sha256=EXPECTED, bytes=size))
        code = process.wait(timeout=30)
    finally:
        process.stdout.close()
        if process.poll() is None:
            process.kill()
            process.wait()
    commands.append(dict(command=command, exitCode=code))
    paths = []
    for oid, kind in refs:
        if kind not in ('tree', 'commit'):
            continue
        command = ['git', 'ls-tree', '-r', '-z', oid, '--', SOURCE]
        status, output = run(command)
        commands.append(dict(command=command, exitCode=status))
        if status == 0:
            for line in output.split(b'\0'):
                if line:
                    paths.append(line.decode('utf-8', errors='replace'))
    if code != 0 or commits is None or any(c['exitCode'] != 0 for c in commands if c['command'][1] != 'rev-parse'):
        raise ValueError('Git object search incomplete')
    return dict(schemaVersion=1, scope='read-only-local-git-objects', expectedSha256=EXPECTED,
                reachableCommits=commits, referenceObjectTypes=[kind for _, kind in refs],
                objectCounts=counts, matches=matches, referencedSourcePaths=paths, commands=commands,
                limitation='All locally available Git objects were hashed without checkout. Missing remote or expired objects cannot be searched.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(search(), stream, indent=2)
        stream.write('\n')
