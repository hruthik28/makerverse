import { expect, test } from '@playwright/test';

test('serves the packaged application and database readiness', async ({ page, request }) => {
  const ready = await request.get('/api/v1/health/ready');
  expect(ready.ok()).toBeTruthy();
  expect(await ready.json()).toMatchObject({ status: 'ready' });
  const live = await request.get('/api/v1/health/live');
  expect(live.ok()).toBeTruthy();
  expect(await live.json()).toMatchObject({ status: 'alive' });
  await page.goto('/');
  await expect(page.locator('body')).toContainText('Your projects');
  await expect(page.locator('script[type="module"][src^="/assets/"]')).toHaveCount(1);
});

test('protects project routes and denies cross-origin writes', async ({ request }) => {
  const projects = await request.get('/api/v1/projects');
  expect([401, 404]).toContain(projects.status());
  const crossOrigin = await request.post('/api/v1/auth/login', {
    headers: { Origin: 'https://untrusted.invalid' },
    data: {},
  });
  expect([401, 403, 404]).toContain(crossOrigin.status());
  expect(crossOrigin.headers()['access-control-allow-origin']).toBeUndefined();
});
