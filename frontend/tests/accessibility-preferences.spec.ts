import { expect, test } from '@playwright/test';

test('reduced motion disables smooth scrolling and keeps keyboard focus visible', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.goto('/');
  await expect.poll(() => page.evaluate(() => getComputedStyle(document.documentElement).scrollBehavior))
    .toBe('auto');
  const search = page.getByRole('searchbox', { name: 'Search projects by name' });
  await search.focus();
  await page.keyboard.press('Tab');
  const focused = await page.evaluate(() => {
    const element = document.activeElement;
    if (!element) return null;
    const style = getComputedStyle(element);
    return { visible: element.matches(':focus-visible'), outline: style.outlineStyle };
  });
  expect(focused?.visible).toBe(true);
  expect(focused?.outline).not.toBe('none');
});

test('narrow viewport retains keyboard access to confirmation and restores focus', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 800 });
  await page.goto('/');
  const remove = page.getByRole('button', { name: 'Delete Folded study / cube' });
  await remove.focus();
  await page.keyboard.press('Enter');
  const dialog = page.getByRole('dialog', { name: 'Delete Folded study / cube?' });
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Keep project' })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(dialog).toBeHidden();
  await expect(remove).toBeFocused();
  expect(await page.evaluate(() => document.documentElement.scrollWidth))
    .toBeLessThanOrEqual(await page.evaluate(() => document.documentElement.clientWidth));
});
