"""Trace the actual disposable build's plugin realms and inspect its Maven cache."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[2]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    context = 'desktop-linux'

    def docker(*command):
        return subprocess.run(['docker', '--context', context, *command], capture_output=True,
                              text=True, encoding='utf-8', errors='replace', timeout=600, check=True)

    endpoint = json.loads(docker('context', 'inspect', context).stdout)[0]['Endpoints']['docker']['Host']
    if not endpoint.startswith('npipe:////./pipe/docker'):
        raise RuntimeError('Local Docker Desktop required')
    tag = 'makerverse-residual-' + uuid.uuid4().hex + ':local'
    docker('build', '--target', 'build', '--tag', tag, str(ROOT/'backend'))
    try:
        trace = docker('run', '--rm', '--network', 'none', '--entrypoint', 'sh', tag, '-c',
                       'mvn -o -B -X -Dmaven.test.skip=true package').stdout
        # Maven debug output includes environment properties. Retain only dependency
        # trees, class-realm contents and mojo loading lines.
        selected = []
        for line in trace.splitlines():
            if re.match(r'\[DEBUG\] (?:[ +|\\-]*(?:[\w.-]+:){2,}|\s+Included: |Created new class realm plugin>|Loading mojo )', line):
                selected.append(line)
        filesystem = docker('run', '--rm', '--network', 'none', '--entrypoint', 'sh', tag, '-c',
                            'find /usr/share/maven /root/.m2 -name "plexus-utils*.jar" -print').stdout
        jar_entries = docker('run','--rm','--network','none','--entrypoint','sh',tag,'-c',
                             'jar tf target/makerverse-app-0.1.0-SNAPSHOT.jar').stdout
        for name in ('BrickRevisionExportService','BrickSavedRevisionExportController','ProjectListingPersistence'):
            if not re.search(r'BOOT-INF/classes/.*/'+name+r'\.class',jar_entries):
                raise RuntimeError('Missing packaged class: '+name)
        if re.search(r'plexus-utils-(?:3\.5\.1|3\.6\.0)\.jar', filesystem):
            raise RuntimeError('Vulnerable Plexus jar remains in build filesystem')
        if 'plexus-utils:jar:3.6.1' not in '\n'.join(selected):
            raise RuntimeError('Patched Plexus missing from resolved plugin realms')
        with args.output.open('x', encoding='utf-8') as out:
            json.dump(dict(trace=selected, filesystem=filesystem.splitlines(), offlineBuild=True,
                           packagedClasses=['BrickRevisionExportService','BrickSavedRevisionExportController','ProjectListingPersistence']), out, indent=2)
            out.write('\n')
    finally:
        docker('image', 'rm', tag)


if __name__ == '__main__':
    main()
