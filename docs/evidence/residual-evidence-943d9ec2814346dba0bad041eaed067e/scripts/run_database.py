"""Run the residual database probe through the approved disposable runner."""
import os
import argparse
from pathlib import Path
import subprocess
import tempfile
import uuid

ROOT = Path(__file__).resolve().parents[2]
TEMPLATE = ROOT/'frontend/scripts/test-e2e.ps1'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--probe', choices=('database','exports'), default='database')
    args = parser.parse_args()
    output = ROOT/'docs/evidence'/('engineering-local-'+uuid.uuid4().hex)
    output.mkdir()
    script = TEMPLATE.read_text(encoding='utf-8-sig')
    start = '    # Failure-path tests substitute commands and never connect to PostgreSQL.'
    end = '\n} catch {\n    $originalFailure'
    startup = '    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build app mailpit'
    if any(script.count(s) != 1 for s in (start, end, startup)):
        raise RuntimeError('Disposable runner changed')
    before, rest = script.split(start)
    _, after = rest.split(end)
    setup = """    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --rm migrate
    if ($LASTEXITCODE -ne 0) { throw 'Disposable migration failed.' }
"""
    if args.probe == 'exports':
        setup += "    [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED','true','Process')\n"
    before = before.replace(startup, setup+startup)
    hook = f"""    & python -B (Join-Path $PSScriptRoot '../../ops/residual-verification/{args.probe}.py') --project $projectName --context $dockerContextArgs[1] --output $env:MAKERVERSE_BENCH_OUTPUT
    if ($LASTEXITCODE -ne 0) {{ throw 'Residual probe failed.' }}
    $exitCode = 0
"""
    fd, name = tempfile.mkstemp(prefix='residual-e2e-', suffix='.ps1', dir=TEMPLATE.parent)
    try:
        with os.fdopen(fd, 'w', encoding='utf-8-sig') as f: f.write(before+hook+end+after)
        with (output/'runner.log').open('w', encoding='utf-8') as log:
            result = subprocess.run(['pwsh','-NoProfile','-File',name], cwd=ROOT,
                                    env=dict(os.environ, MAKERVERSE_BENCH_OUTPUT=str(output)),
                                    stdout=log, stderr=subprocess.STDOUT)
        print(output, 'exit='+str(result.returncode), flush=True)
        return result.returncode
    finally: Path(name).unlink(missing_ok=True)


if __name__ == '__main__': raise SystemExit(main())
