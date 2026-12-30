import { expect, test } from '@playwright/test';

test('verification link remains available after initialization and is removed from the address bar', async ({ page }) => {
  await page.goto('/#/verify-email?token=synthetic-test-token');
  await expect(page.getByRole('heading', { name: 'Verify your email' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Verify email', exact: true })).toBeVisible();
  await expect(page).toHaveURL(/#\/verify-email$/);
});

test('reset link remains available after initialization and is removed from the address bar', async ({ page }) => {
  await page.goto('/#/reset-password?token=synthetic-test-token');
  await expect(page.getByRole('heading', { name: 'Choose a new password' })).toBeVisible();
  await expect(page.getByLabel('New password', { exact: true })).toBeVisible();
  await expect(page).toHaveURL(/#\/reset-password$/);
});

test('guest browsing is available from sign in without creating an account', async ({ page }) => {
  await page.route('**/api/v1/auth/session', route => route.fulfill({ status: 401, body: '{}' }));
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Explore as guest' }).click();
  await expect(page).toHaveURL(/#\/projects$/);
  await expect(page.getByRole('heading', { name: 'Your projects' })).toBeVisible();
  await page.goto('/#/book-calculation');
  await expect(page.getByRole('heading', { name: 'Guest session' })).toBeVisible();
  await page.reload();
  await expect(page.getByRole('heading', { name: 'Guest session' })).toBeVisible();
  await page.getByRole('link', { name: 'Back to studios' }).click();
  await page.getByRole('link', { name: /Brick Studio/ }).click();
  await expect(page.getByRole('heading', { name: 'Guest session' })).toBeVisible();
});

test('an application account is reused across studio navigation', async ({ page }) => {
  let sessionChecks = 0;
  await page.route('**/api/v1/auth/session', route => {
    sessionChecks++;
    return route.fulfill({ json: { id: '00000000-0000-4000-8000-000000000001', email: 'test@example.invalid' } });
  });
  await page.route('**/api/v1/brick/catalogue', route => route.fulfill({ json: { releaseId: 'TEST', version: 1, parts: [] } }));
  await page.goto('/#/book-calculation');
  await expect(page.getByText('test@example.invalid')).toBeVisible();
  const initialChecks = sessionChecks;
  await page.getByRole('link', { name: 'Projects', exact: true }).click();
  await page.getByRole('link', { name: /Brick Studio/ }).click();
  await expect(page.getByText('test@example.invalid')).toBeVisible();
  expect(sessionChecks).toBe(initialChecks);
});
