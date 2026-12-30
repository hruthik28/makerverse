import { expect, test } from '@playwright/test';

test('select a visual part and edit it directly in the workspace', async ({ page }) => {
  const unit = { partCode: 'unit', sizeX: 1, sizeY: 1, sizeZ: 1, colors: ['red', 'blue'],
    rotations: [0, 90, 180, 270], connectionClass: 'stud', description: null };
  const block = { ...unit, partCode: 'block2x2x1', sizeX: 2, sizeY: 2 };
  await page.route('**/api/v1/auth/session', route => route.fulfill({
    json: { id: '11111111-1111-4111-8111-111111111111', email: 'picker@example.invalid' },
  }));
  await page.route('**/api/v1/brick/catalogue', route => route.fulfill({
    json: { releaseId: 'T10-GENERIC-CANDIDATE-1', version: 1, parts: [unit] },
  }));
  await page.route('**/api/v1/brick/catalogue/workbench', route => route.fulfill({
    json: { releaseId: 'GENERIC-WORKBENCH-2', version: 2, parts: [unit, block] },
  }));
  await page.goto('/#/brick-calculation');
  await page.getByRole('button', { name: 'Start empty design' }).click();
  const picker = page.locator('.brick-part-picker');
  await picker.getByRole('button', { name: /block2x2x1/ }).click();
  const preview = page.locator('.brick-chosen-part');
  await expect(preview).toContainText('2 × 2 × 1 grid units');
  await preview.getByLabel('Color').selectOption('blue');
  await preview.getByRole('button', { name: 'Add selected part' }).click();
  const controls = page.locator('.brick-selection-controls');
  await expect(controls.getByLabel('Part size')).toHaveValue('block2x2x1');
  await expect(controls.getByLabel('Color')).toHaveValue('blue');
  await controls.getByLabel('Rotation').selectOption('90');
  await controls.getByLabel('X position').fill('1');
  await controls.getByLabel('X position').press('Enter');
  await expect(controls.getByLabel('X position')).toHaveValue('1');
  await page.getByRole('button', { name: 'Delete part' }).click();
  await expect(controls).toHaveCount(0);
  await page.getByRole('button', { name: 'Undo placement' }).click();
  await expect(page.getByRole('button', { name: /Select block2x2x1 at X 1/ })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Add placement', exact: true })).toHaveCount(0);
});
