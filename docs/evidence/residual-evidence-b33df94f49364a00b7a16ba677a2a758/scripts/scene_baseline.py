"""Benchmark the sealed previous preview on the same host as the candidate."""
import argparse
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT/'docs/evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/source/frontend/src/studios/brick'
DEST = ROOT/'frontend/src/studios/brick'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    preview = DEST/'BrickPreviewResidualBaseline.tsx'
    scene = DEST/'brickSceneResidualBaseline.ts'
    created = []
    try:
        for target, source, old, new in (
            (preview, BASE/'BrickPreview.tsx', "'./brickScene'", "'./brickSceneResidualBaseline'"),
            (scene, BASE/'brickScene.ts', '', ''),
        ):
            content = source.read_text(encoding='utf-8')
            if old:
                if content.count(old) != 1: raise RuntimeError('Unexpected baseline import')
                content = content.replace(old, new)
            with target.open('x', encoding='utf-8') as out:
                created.append(target)
                out.write(content)
        # The benchmark runner always creates and removes its own entry point.
        entry = ROOT/'ops/engineering-hardening/scene.tsx'
        subprocess.run([sys.executable, '-B', str(entry.with_suffix('.py')),
                        '--output', str(args.output), '--baseline-preview'], check=True)
    finally:
        for path in created: path.unlink()


if __name__ == '__main__': main()
