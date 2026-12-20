"""Run database and export probes in the sanctioned disposable stack."""
import os
from pathlib import Path
import subprocess
import tempfile
import uuid

ROOT = Path(__file__).resolve().parents[2]
TEMPLATE = ROOT/'frontend/scripts/test-e2e.ps1'

def main():
    output = ROOT/'docs/evidence'/('engineering-local-'+uuid.uuid4().hex)
    output.mkdir()
    script = TEMPLATE.read_text(encoding='utf-8-sig')
    start = '    # Failure-path tests substitute commands and never connect to PostgreSQL.'
    end = '\n} catch {\n    $originalFailure'
    startup = '    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build app mailpit'
    if script.count(start) != 1 or script.count(end) != 1 or script.count(startup) != 1:
        raise RuntimeError('Disposable runner changed; review integration')
    before, rest = script.split(start)
    _, after = rest.split(end)
    setup = """    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --rm migrate
    if ($LASTEXITCODE -ne 0) { throw 'Disposable migration failed.' }
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --rm cursor-clock-provisioner
    if ($LASTEXITCODE -ne 0) { throw 'Disposable clock provisioning failed.' }
    [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ENABLED','true','Process')
    [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_LISTING_ENABLED','true','Process')
    [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED','true','Process')
"""
    before = before.replace(startup, setup+startup)
    hook = """    & python -B (Join-Path $PSScriptRoot '../../ops/engineering-hardening/probe.py') --project $projectName --context $dockerContextArgs[1] --output $env:MAKERVERSE_BENCH_OUTPUT
    if ($LASTEXITCODE -ne 0) { throw 'Engineering probe failed.' }
    $exitCode = 0
"""
    fd, name = tempfile.mkstemp(prefix='engineering-e2e-', suffix='.ps1', dir=TEMPLATE.parent)
    try:
        with os.fdopen(fd,'w',encoding='utf-8-sig') as f: f.write(before+hook+end+after)
        env = dict(os.environ, MAKERVERSE_BENCH_OUTPUT=str(output))
        with (output/'runner.log').open('w',encoding='utf-8') as log:
            result = subprocess.run(['pwsh','-NoProfile','-File',name],cwd=ROOT,env=env,
                                    stdout=log,stderr=subprocess.STDOUT)
        print(f'{output} exit={result.returncode}',flush=True)
        return result.returncode
    finally: Path(name).unlink(missing_ok=True)

if __name__ == '__main__': raise SystemExit(main())
