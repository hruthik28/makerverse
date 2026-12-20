import { defineConfig, devices } from '@playwright/test';

const url = process.env.MAKERVERSE_SMOKE_URL;
if (!url) throw new Error('MAKERVERSE_SMOKE_URL must identify the approved target.');
const target = new URL(url);
if (target.username || target.password || target.search || target.hash || target.pathname !== '/'
  || (target.protocol !== 'https:' && target.origin !== 'http://127.0.0.1:8080')) {
  throw new Error('Smoke target must be HTTPS or the isolated local CI endpoint.');
}
export default defineConfig({
  testDir: './production-smoke',
  workers: 1,
  reporter: 'list',
  use: { ...devices['Desktop Chrome'], baseURL: target.origin, trace: 'off', screenshot: 'off' },
});
