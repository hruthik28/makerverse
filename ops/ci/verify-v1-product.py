"""Run V1 browser acceptance on the existing isolated disposable database runner.

This is separate from the sealed historical CI receipt contract.
"""
import importlib.util
import os
from pathlib import Path

if os.environ.get('MAKERVERSE_CI_REGRESSION_PATH'):
    raise SystemExit('V1 acceptance cannot issue a historical CI receipt.')

spec = importlib.util.spec_from_file_location('disposable_runner', Path(__file__).with_name('verify-database.py'))
runner = importlib.util.module_from_spec(spec)
spec.loader.exec_module(runner)
original_environment = runner.browser_environment


def v1_environment(env):
    result = original_environment(env)
    result.update(MAKERVERSE_PAPER_INTEGRATION_ENABLED='true', MAKERVERSE_V1_STUDIOS_ENABLED='true')
    return result


runner.browser_environment = v1_environment
runner.BROWSER_SPECS = (*runner.BROWSER_SPECS, 'tests/accessibility-preferences.spec.ts',
                        'tests/paper-disposable-api.spec.ts', 'tests/studio-templates.spec.ts')
runner.main()
