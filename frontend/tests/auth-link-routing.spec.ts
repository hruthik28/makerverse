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
  await page.goto('/#/auth');
  await page.getByRole('link', { name: 'Explore as guest' }).click();
  await expect(page).toHaveURL(/#\/projects$/);
  await expect(page.getByRole('heading', { name: 'Your projects' })).toBeVisible();
});
