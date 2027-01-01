import { pathToFileURL } from 'node:url';
import { createInterface } from 'node:readline/promises';
import { stdin, stdout } from 'node:process';

const origin = 'https://makerverse-acceptance-tls.onrender.com';
const routes = new Map([
  ['/api/v1/auth/registrations', 'registration'],
  ['/api/v1/auth/registrations/verify', 'verification'],
  ['/api/v1/auth/password/reset-requests', 'reset-request'],
  ['/api/v1/auth/password/resets', 'reset-redemption'],
  ['/api/v1/auth/login', 'login'],
  ['/api/v1/auth/logout', 'logout'],
]);

// Never retain query strings, tokens, addresses, request bodies or headers.
export function classifyResponse(url, method, status) {
  try {
    const parsed = new URL(url);
    const route = parsed.origin === origin && method === 'POST' && routes.get(parsed.pathname);
    return route && Number.isInteger(status) ? { route, status } : null;
  } catch { return null; }
}

async function main() {
  if (!stdin.isTTY || !stdout.isTTY || !process.argv.includes('--authorized-controlled-recipient')) {
    throw new Error('Interactive authorization required.');
  }
  const terminal = createInterface({ input: stdin, output: stdout });
  let browser;
  try {
    const decision = await terminal.question('Confirm the owner designated the recipient and approved acceptance email testing. Type AUTHORIZE to continue: ');
    if (decision !== 'AUTHORIZE') return;
    const { chromium } = await import('@playwright/test');
    browser = await chromium.launch({ headless: false });
    const context = await browser.newContext();
    const page = await context.newPage();
    const events = [];
    page.on('response', response => {
      const event = classifyResponse(response.url(), response.request().method(), response.status());
      if (event) events.push(event);
    });
    await page.goto(origin);
    await terminal.question('Use the browser with the designated mailbox to register, verify and reset. Press Enter when finished: ');
    const verification = await terminal.question('Did the recipient actually receive the verification message? [yes/no] ');
    const reset = await terminal.question('Did the recipient actually receive the reset message? [yes/no] ');
    console.log(JSON.stringify({
      observedAt: new Date().toISOString(), origin, events,
      operatorReportedReceipt: { verification: verification === 'yes', reset: reset === 'yes' },
      note: 'Receipt is operator-reported. Check successful redemption and session revocation separately.'
    }, null, 2));
  } finally {
    if (browser) await browser.close();
    terminal.close();
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(() => {
    console.error('Controlled observation stopped. Check authorization and browser availability.');
    process.exitCode = 1;
  });
}
