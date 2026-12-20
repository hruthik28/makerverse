import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';

const routes = [
  '/',
  '/#/new',
  '/#/workspace/p1/paper',
  '/#/materials/p1/paper',
  '/#/validation/p1/paper',
  '/#/instructions/p1/paper',
  '/#/export/p1/paper',
  '/#/workspace/p2/book',
  '/#/materials/p2/book',
  '/#/validation/p2/book',
  '/#/instructions/p2/book',
  '/#/export/p2/book',
  '/#/workspace/p3/brick',
  '/#/materials/p3/brick',
  '/#/validation/p3/brick',
  '/#/instructions/p3/brick',
  '/#/export/p3/brick',
];

test('prototype routes have no axe WCAG 2.2 A/AA or WCAG 2.1 AA violations', async ({ page }) => {
  test.setTimeout(120_000);
  await page.route('**/api/v1/health', (route) => route.fulfill({
    status: 503,
    contentType: 'application/problem+json',
    body: JSON.stringify({ code: 'SERVICE_UNAVAILABLE' }),
  }));
  const check = async (state: string) => {
    const results = await new AxeBuilder({ page })
      .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
      .analyze();
    expect(results.violations, `${state}: ${JSON.stringify(results.violations.map(({ id, impact, nodes }) => ({ id, impact, nodes: nodes.map(({ target, failureSummary }) => ({ target, failureSummary })) })) )}`).toEqual([]);
  };

  for (const viewport of [{ width: 1440, height: 960 }, { width: 390, height: 844 }]) {
    await page.setViewportSize(viewport);
    for (const route of routes) {
      await page.goto(route);
      await check(`${viewport.width}x${viewport.height} ${route}`);
    }
  }

  await page.setViewportSize({ width: 1440, height: 960 });
  await page.goto('/');
  await page.getByRole('searchbox', { name: 'Search projects by name' }).fill('no matching project');
  await check('dashboard empty result');

  await page.goto('/');
  await page.getByRole('button', { name: 'Delete Folded study / cube' }).click();
  await check('project deletion confirmation dialog');
  await page.getByRole('button', { name: 'Keep project' }).click();

  await page.goto('/#/export/p1/paper');
  await page.getByRole('button', { name: 'Why can’t I export?' }).click();
  await check('export explanation status message');

  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/#/workspace/p1/paper');
  await page.getByRole('button', { name: 'Show workspace properties' }).click();
  await check('mobile workspace inspector expanded');
});
