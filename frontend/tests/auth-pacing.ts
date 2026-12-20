import { test as base, type BrowserContext } from '@playwright/test';

// One Playwright worker owns this scheduler. Requests still reach the real API.
// The disposable proxy shares a source address across browser contexts.
export function createAuthPacer(now = () => performance.now(),
  sleep = (ms: number) => new Promise<void>(resolve => setTimeout(resolve, ms))) {
  const last = new Map<string, number>();
  let queue = Promise.resolve();
  return (path: string) => {
    const turn = queue.then(async () => {
      const previous = last.get(path);
      if (previous !== undefined) {
        const delay = previous + 2100 - now();
        if (delay > 0) await sleep(delay);
      }
      last.set(path, now());
    });
    queue = turn.catch(() => {});
    return turn;
  };
}

const pace = createAuthPacer();
const limitedPaths = new Set(['csrf', 'registrations', 'registrations/resend', 'registrations/verify',
  'login', 'password/reset-requests', 'password/resets', 'password/change']);

export async function paceAuthRequests(context: BrowserContext) {
  await context.route('**/api/v1/auth/**', async route => {
    const path = new URL(route.request().url()).pathname.slice('/api/v1/auth/'.length);
    if (limitedPaths.has(path)) await pace(path);
    await route.continue();
  });
}

export const test = base.extend({
  context: async ({ context }, use) => {
    await paceAuthRequests(context);
    await use(context);
  },
});
