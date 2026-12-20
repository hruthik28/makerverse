"""Run the same local SVG benchmark before and after source changes."""
import argparse
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
FRONT = ROOT / 'frontend'

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--baseline-preview', action='store_true')
    args = parser.parse_args()
    html, tsx = FRONT/'engineering-scene.html', FRONT/'engineering-scene.tsx'
    if html.exists() or tsx.exists():
        raise RuntimeError('Benchmark paths already exist')
    server = None
    log = tempfile.TemporaryFile()
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    env = dict(os.environ, MAKERVERSE_SCENE_PORT=str(port))
    installed = Path.home()/'AppData/Local/ms-playwright'
    if 'PLAYWRIGHT_BROWSERS_PATH' not in env and installed.is_dir():
        env['PLAYWRIGHT_BROWSERS_PATH'] = str(installed)
    try:
        html.write_text('<div id="root"></div><script type="module" src="/engineering-scene.tsx"></script>', encoding='utf-8')
        entry = (HERE/'scene.tsx').read_text(encoding='utf-8')
        if args.baseline_preview:
            entry = entry.replace("./src/studios/brick/BrickPreview'", "./src/studios/brick/BrickPreviewResidualBaseline'")
        tsx.write_text(entry, encoding='utf-8')
        server = subprocess.Popen(['node','node_modules/vite/bin/vite.js','--host','127.0.0.1','--port',str(port),'--strictPort','--bypass-lock'],
                                  cwd=FRONT, stdout=log, stderr=subprocess.STDOUT)
        for _ in range(100):
            if server.poll() is not None:
                log.seek(0)
                raise RuntimeError('Vite exited before readiness: '+log.read().decode('utf-8', errors='replace'))
            try:
                with urllib.request.urlopen(f'http://127.0.0.1:{port}/engineering-scene.html', timeout=1):
                    break
            except OSError: time.sleep(.3)
        else: raise RuntimeError('Vite readiness timed out')
        run = subprocess.run(['node',str(HERE/'scene.cjs')], cwd=FRONT, capture_output=True,
                             text=True, encoding='utf-8', errors='replace', timeout=300, env=env)
        if run.returncode: raise RuntimeError(run.stderr)
        result = json.loads(run.stdout)
        with args.output.open('x', encoding='utf-8') as f: json.dump(result,f,indent=2); f.write('\n')
    finally:
        if server and server.poll() is None:
            server.terminate()
            try: server.wait(timeout=10)
            except subprocess.TimeoutExpired: server.kill(); server.wait()
        html.unlink(missing_ok=True); tsx.unlink(missing_ok=True)
        log.close()

if __name__ == '__main__': main()
