"""Run the focused latency probe through the existing disposable runner."""
import os
from pathlib import Path
import subprocess
import tempfile
import uuid

ROOT = Path(__file__).resolve().parents[2]
TEMPLATE = ROOT / 'frontend/scripts/test-e2e.ps1'


def main():
    output = ROOT / 'docs/evidence' / ('closure-local-' + uuid.uuid4().hex)
    output.mkdir()
    script = TEMPLATE.read_text(encoding='utf-8-sig')
    start = '    # Failure-path tests substitute commands and never connect to PostgreSQL.'
    end = '\n} catch {\n    $originalFailure'
    startup = '    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build app mailpit'
    if any(script.count(s) != 1 for s in (start, end, startup)):
        raise RuntimeError('Disposable runner changed')
    before, rest = script.split(start)
    _, after = rest.split(end)
    # No request paths, addresses, cookies or headers are recorded.
    override = """services:
  app:
    environment:
      SERVER_TOMCAT_ACCESSLOG_ENABLED: "true"
      SERVER_TOMCAT_ACCESSLOG_DIRECTORY: "/tmp"
      SERVER_TOMCAT_ACCESSLOG_PREFIX: "closure-access"
      SERVER_TOMCAT_ACCESSLOG_SUFFIX: ".log"
      SERVER_TOMCAT_ACCESSLOG_ROTATE: "false"
      SERVER_TOMCAT_ACCESSLOG_BUFFERED: "false"
      SERVER_TOMCAT_ACCESSLOG_PATTERN: "%m %s %D"
"""
    paths = []
    try:
        fd, config = tempfile.mkstemp(prefix='closure-compose-', suffix='.yaml', dir=TEMPLATE.parent)
        paths.append(Path(config))
        with os.fdopen(fd, 'w', encoding='utf-8') as f:
            f.write(override)
        quoted = "'" + config.replace("'", "''") + "'"
        command = startup.replace('--file $composeFile', '--file $composeFile --file ' + quoted)
        setup = """    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --rm migrate
    if ($LASTEXITCODE -ne 0) { throw 'Disposable migration failed.' }
"""
        before = before.replace(startup, setup + command)
        hook = """    & python -B (Join-Path $PSScriptRoot '../../ops/final-closure/latency.py') --project $projectName --context $dockerContextArgs[1] --output $env:MAKERVERSE_BENCH_OUTPUT
    if ($LASTEXITCODE -ne 0) { throw 'Latency probe failed.' }
    $exitCode = 0
"""
        fd, name = tempfile.mkstemp(prefix='closure-e2e-', suffix='.ps1', dir=TEMPLATE.parent)
        paths.append(Path(name))
        with os.fdopen(fd, 'w', encoding='utf-8-sig') as f:
            f.write(before + hook + end + after)
        with (output / 'runner.log').open('w', encoding='utf-8') as log:
            result = subprocess.run(['pwsh', '-NoProfile', '-File', name], cwd=ROOT,
                env=dict(os.environ, MAKERVERSE_BENCH_OUTPUT=str(output)),
                stdout=log, stderr=subprocess.STDOUT)
        print(output, 'exit=' + str(result.returncode), flush=True)
        return result.returncode
    finally:
        for path in paths:
            path.unlink(missing_ok=True)


if __name__ == '__main__':
    raise SystemExit(main())
