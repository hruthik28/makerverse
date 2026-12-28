import { spawnSync } from 'node:child_process';

const args = process.argv.slice(2);
const index = args.findIndex(arg => arg.startsWith('--reporter='));
if (index < 0) args.push('--reporter=list,./scripts/safe-playwright-reporter.cjs');
else args[index] += ',./scripts/safe-playwright-reporter.cjs';
const result = spawnSync(process.execPath, ['node_modules/@playwright/test/cli.js', 'test', ...args], { stdio: 'inherit' });
if (result.error) throw result.error;
process.exit(result.status ?? 1);
