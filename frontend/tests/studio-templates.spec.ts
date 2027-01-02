import { expect, test } from '@playwright/test';

test('Paper template suggestions require confirmation and reject unsupported names', async ({ page }) => {
  await page.route('**/api/v1/auth/session', route => route.fulfill({ status: 401 }));
  await page.goto('/#/paper-workspace');
  const library = page.getByRole('region', { name: 'Studio templates' });
  await library.getByLabel('Template name').fill('square pyramid');
  await library.getByRole('button', { name: 'Suggest' }).click();
  await expect(page.getByRole('img', { name: 'Cube validated net' })).toBeVisible();
  await expect(library.getByText('baseEdge: 30 mm · height: 35 mm')).toBeVisible();
  await library.getByRole('button', { name: 'Cancel' }).click();
  await expect(page.getByRole('img', { name: 'Cube validated net' })).toBeVisible();
  await library.getByLabel('Template name').fill('unsupported model');
  await library.getByRole('button', { name: 'Suggest' }).click();
  await expect(library.getByRole('status')).toContainText('No exact match');
  await library.getByLabel('Browse templates').selectOption('SQUARE_PYRAMID');
  await expect(library.getByText('Template revision 1')).toBeVisible();
  await expect(library.getByRole('button', { name: 'Confirm and apply' })).toBeDisabled();
  await library.getByLabel('I have reviewed these parameters').check();
  await library.getByRole('button', { name: 'Confirm and apply' }).click();
  await expect(page.getByRole('img', { name: 'Square pyramid validated net' })).toBeVisible();
});
