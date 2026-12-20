"""Validate the complete focused-check inventory recorded by run-closure-checks."""
import importlib.util
import json
from pathlib import Path

from evaluate import ROOT, load, timestamp


def extract(log):
    text = log.read_text(encoding='utf-8-sig')
    marker = '\n{\n  "environment":'
    start = text.find(marker)
    if start < 0:
        raise ValueError('Focused check report missing')
    return json.loads(text[start + 1:])


def validate(report):
    current = any(c.get('command', [])[-1:] == ['ops/verification/verify-current-visual.py'] for c in report['checks'])
    script = 'run-current-closure-checks.py' if current else 'run-closure-checks.py'
    spec = importlib.util.spec_from_file_location('closure_checks', ROOT / 'ops/verification' / script)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    checks = report['checks']
    if report.get('environment') != 'local' or len(checks) != len(module.CHECKS):
        raise ValueError('Incomplete focused check inventory')
    for check, (directory, command) in zip(checks, module.CHECKS):
        if (check['directory'] != directory or check['command'][1:] != command[1:] or check['exitCode'] != 0
                or timestamp(check['startUtc']) > timestamp(check['endUtc'])):
            raise ValueError('Failed or mismatched focused check')
    return True
