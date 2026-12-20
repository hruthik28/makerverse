import { expect, test } from '@playwright/test';
import { captureVisual } from './visual-capture';

const prototypeRoutes = [
  { name: 'dashboard', route: '/', heading: 'Your projects' },
  { name: 'new-project', route: '/#/new', heading: 'Start a project' },
  ...(['paper', 'book', 'brick'] as const).flatMap((studio, index) =>
    (['workspace', 'materials', 'validation', 'instructions', 'export'] as const).map((screen) => ({
      name: `${studio}-${screen}`, route: `/#/${screen}/p${index + 1}/${studio}`,
      heading: { workspace: ['Folded study / cube', 'Field notes, A5', 'Garden kiosk'][index], materials: 'Materials & parts', validation: 'Design review',
        instructions: 'Build instructions', export: 'Export preview' }[screen],
    }))),
];
const entryRoutes = [
  { name: 'auth', route: '/#/auth', heading: 'Welcome back' },
  { name: 'book-entry', route: '/#/book-calculation', heading: 'Book calculation' },
  { name: 'brick-entry', route: '/#/brick-calculation', heading: 'Brick calculation' },
];

test('Brick sample disclosures and canvas controls remain separate at responsive widths', async ({ page }) => {
  for (const viewport of [{ width: 390, height: 844 }, { width: 900, height: 900 }, { width: 1440, height: 960 }]) {
    await page.setViewportSize(viewport);
    await page.goto('/#/workspace/p3/brick');
    await expect(page.getByText('Sample illustration', { exact: true })).toBeVisible();
    await expect(page.getByText('Not a calculated design', { exact: true })).toBeVisible();
    const caption = page.locator('.brick-scene-label');
    const controls = page.locator('.canvas-controls');
    await expect(caption).toContainText('Sample structure');
    await expect(caption).toContainText('not placed parts');
    await expect(controls).toBeVisible();
    const captionBox = await caption.boundingBox();
    const controlsBox = await controls.boundingBox();
    expect(captionBox).not.toBeNull();
    expect(controlsBox).not.toBeNull();
    expect(captionBox!.y + captionBox!.height).toBeLessThanOrEqual(controlsBox!.y);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  }
});

for (const viewport of [{ width: 1440, height: 960 }, { width: 900, height: 900 }, { width: 390, height: 844 }]) {
  test(`visual route matrix at ${viewport.width}px`, async ({ page }) => {
    test.setTimeout(180_000);
    await page.setViewportSize(viewport);
    // Prototype screens intentionally use a synthetic service status only.
    await page.route('**/api/v1/health', (route) => route.fulfill({ status: 503,
      contentType: 'application/problem+json', body: JSON.stringify({ code: 'SERVICE_UNAVAILABLE' }) }));
    for (const item of [...prototypeRoutes, ...entryRoutes]) {
      await page.goto(item.route);
      const main = page.getByRole('main');
      await expect(main).toBeVisible();
      await expect(main.getByRole('heading', { name: item.heading, level: 1 })).toBeVisible();
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), item.name).toBeTruthy();
      await captureVisual(page, `${item.name}-${viewport.width}`, 'visual-matrix');
    }
  });
}
