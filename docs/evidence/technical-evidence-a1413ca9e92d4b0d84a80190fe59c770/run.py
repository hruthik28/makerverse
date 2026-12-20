"""Run a focused benchmark inside the sanctioned disposable E2E lifecycle."""
import os
from pathlib import Path
import subprocess
import tempfile
import uuid

ROOT = Path(__file__).resolve().parents[2]
TEMPLATE = ROOT / 'frontend/scripts/test-e2e.ps1'


def main():
    run_id = uuid.uuid4().hex
    output = ROOT / 'docs/evidence' / ('technical-local-' + run_id)
    output.mkdir()
    script = TEMPLATE.read_text(encoding='utf-8-sig')
    start = '    # Failure-path tests substitute commands and never connect to PostgreSQL.'
    end = '\n} catch {\n    $originalFailure'
    if script.count(start) != 1 or script.count(end) != 1:
        raise RuntimeError('Disposable runner structure changed; review integration')
    before, rest = script.split(start)
    before = before.replace("'MAKERVERSE_PROJECT_DETAIL_ENABLED', 'false'", "'MAKERVERSE_PROJECT_DETAIL_ENABLED', 'true'")
    before = before.replace("'MAKERVERSE_CURSOR_ENABLED', 'false'", "'MAKERVERSE_CURSOR_ENABLED', 'true'")
    before = before.replace("'MAKERVERSE_CURSOR_LISTING_ENABLED', 'false'", "'MAKERVERSE_CURSOR_LISTING_ENABLED', 'true'")
    startup = '    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build app mailpit'
    if before.count(startup) != 1:
        raise RuntimeError('Disposable startup structure changed; review clock provisioning')
    before = before.replace(startup, '''    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --rm migrate
    if ($LASTEXITCODE -ne 0) { throw 'Disposable migration failed.' }
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --rm cursor-clock-provisioner
    if ($LASTEXITCODE -ne 0) { throw 'Disposable clock provisioning failed.' }
''' + startup)
    _, after = rest.split(end)
    hook = '''    & python -B (Join-Path $PSScriptRoot '../../ops/technical-evidence/measure.py') --project $projectName --context $dockerContextArgs[1] --output $env:MAKERVERSE_BENCH_OUTPUT
    if ($LASTEXITCODE -ne 0) { throw 'Focused technical measurement failed.' }
    $exitCode = 0
'''
    # Keep the runner's local-context validation, secret generation and ownership-checked cleanup.
    fd, name = tempfile.mkstemp(prefix='technical-e2e-', suffix='.ps1', dir=TEMPLATE.parent)
    try:
        with os.fdopen(fd, 'w', encoding='utf-8-sig') as f:
            f.write(before + hook + end + after)
        env = os.environ.copy()
        env['MAKERVERSE_BENCH_OUTPUT'] = str(output)
        with (output / 'runner.log').open('w', encoding='utf-8') as log:
            result = subprocess.run(['pwsh', '-NoProfile', '-File', name], cwd=ROOT,
                                    env=env, stdout=log, stderr=subprocess.STDOUT)
        print(f'{output} exit={result.returncode}', flush=True)
        return result.returncode
    finally:
        Path(name).unlink(missing_ok=True)


if __name__ == '__main__':
    raise SystemExit(main())
