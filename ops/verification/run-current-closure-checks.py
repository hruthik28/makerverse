"""Run the full focused inventory with current-source visual provenance checks."""
import importlib.util
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('historical_checks', ROOT / 'ops/verification/run-closure-checks.py')
checks = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checks)
checks.CHECKS = [(directory, [*command[:-1], 'ops/verification/verify-current-visual.py'])
                 if command[-1] == 'docs/closure/visual-verify.py' else (directory, command)
                 for directory, command in checks.CHECKS]
CHECKS = checks.CHECKS

if __name__ == '__main__':
    raise SystemExit(checks.main())
