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
    return route && Number.isInteger(status) && status >= 100 && status <= 599 ? { route, status } : null;
  } catch { return null; }
}

// Acknowledgement alone is not delivery. This is an operator-assisted
// observation, and cannot authenticate the recipient or the provider.
export function assessObservation(events, confirmations) {
  const required = [['registration', 202], ['verification', 200],
    ['reset-request', 202], ['reset-redemption', 204], ['login', 200]];
  let next = 0;
  for (const event of events) {
    if (next < required.length && event.route === required[next][0] && event.status === required[next][1]) next++;
  }
  const checks = ['verificationReceipt', 'resetReceipt', 'resetReplayRejected', 'oldSessionRevoked'];
  return {
    workflowResponsesObserved: next === required.length,
    operatorConfirmationsComplete: checks.every(key => confirmations[key] === true),
    deliveryIndependentlyVerified: false,
  };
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
      if (event && events.length < 256) events.push(event);
    });
    await page.goto(origin);
    await terminal.question('Register, verify, reset and log in with the designated account. Check reset replay and the old session in a separate browser context. Press Enter when finished: ');
    const confirmations = {};
    for (const [key, question] of [
      ['verificationReceipt', 'Did the designated recipient receive the verification message?'],
      ['resetReceipt', 'Did the designated recipient receive the reset message?'],
      ['resetReplayRejected', 'Was a second redemption of the reset link rejected?'],
      ['oldSessionRevoked', 'Was the old session rejected after reset?'],
    ]) confirmations[key] = (await terminal.question(question + ' [yes/no] ')).trim() === 'yes';
    console.log(JSON.stringify({
      observedAt: new Date().toISOString(), origin, events, operatorConfirmations: confirmations,
      assessment: assessObservation(events, confirmations),
      note: 'Receipt, replay and revocation are operator-reported. Obtain controlled evidence for independent verification.'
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
