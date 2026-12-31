import { expect, test } from '@playwright/test';

test('the application declares a servable SVG favicon', async ({ page, request }) => {
  await page.goto('/');
  const icon = page.locator('link[rel="icon"]');
  await expect(icon).toHaveAttribute('href', '/favicon.svg');
  const response = await request.get('/favicon.svg');
  expect(response.ok()).toBeTruthy();
  expect(response.headers()['content-type']).toContain('image/svg+xml');
});

test('the live project view exposes account navigation', async ({ page }) => {
  test.skip(!process.env.MAKERVERSE_E2E_PROJECT, 'Disposable live listing is disabled');
  await page.goto('/#/projects?mode=live');
  await expect(page.getByRole('button', { name: /account/i })).toHaveText('Account');
});

async function mockHealthForFrontendOnlyTest(page: import('@playwright/test').Page) {
  await page.route('**/api/v1/health', (route) => route.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ status: 'ok', database: 'connected' }),
  }));
}

test('the frontend proxy reaches the real backend and handles a service failure without a false success', async ({ page, request }) => {
  const response = await request.get('/api/v1/health');
  expect(response.ok()).toBeTruthy();
  await expect(response).toBeOK();
  expect(await response.json()).toMatchObject({ status: 'ok', database: 'connected' });

  await page.goto('/');
  await expect(page.getByRole('status')).toContainText('Application service connected');

  await page.route('**/api/v1/health', async (route) => {
    await route.fulfill({ status: 503, contentType: 'application/problem+json', body: JSON.stringify({ code: 'SERVICE_UNAVAILABLE' }) });
  });
  await page.reload();
  await expect(page.getByRole('status')).toContainText('Application service unavailable');
  await expect(page.getByRole('status')).toContainText('prototype-only');
});
import { mkdirSync } from 'node:fs';

mkdirSync('test-results/visual', { recursive: true });

function contrastRatio(foreground: string, background: string) {
  const luminance = (color: string) => {
    const channels = color.match(/[\d.]+/g)!.slice(0, 3).map(Number).map((channel) => {
      const srgb = channel / 255;
      return srgb <= 0.04045 ? srgb / 12.92 : ((srgb + 0.055) / 1.055) ** 2.4;
    });
    return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
  };
  const [lighter, darker] = [luminance(foreground), luminance(background)].sort((a, b) => b - a);
  return (lighter + 0.05) / (darker + 0.05);
}

test('dashboard filters sample projects and creates a local project in a chosen studio', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  await page.setViewportSize({ width: 1440, height: 960 });
  await page.goto('/');
  await page.screenshot({ path: 'test-results/visual/dashboard-desktop.png', fullPage: true });
  await expect(page.getByRole('status')).toContainText('Application service connected');
  const listingEnabled = Boolean(process.env.MAKERVERSE_E2E_PROJECT?.trim())
    && process.env.MAKERVERSE_PROJECT_LISTING_UI_ENABLED === 'true';
  await expect(page.getByRole('link', { name: 'View saved projects' })).toHaveCount(listingEnabled ? 1 : 0);
  await expect(page).toHaveScreenshot(listingEnabled ? 'dashboard-desktop.png' : 'dashboard-prototype-desktop.png', { fullPage: true });
  await expect(page.getByRole('heading', { name: 'Your projects' })).toBeVisible();
  await expect(page.getByRole('list', { name: 'Projects' }).getByRole('listitem')).toHaveCount(3);

  await page.getByRole('searchbox', { name: 'Search projects by name' }).fill('field');
  await expect(page.getByRole('list', { name: 'Projects' }).getByRole('listitem')).toHaveCount(1);
  await page.getByRole('searchbox', { name: 'Search projects by name' }).clear();

  await page.getByRole('link', { name: 'Folded study / cube' }).click();
  await expect(page.getByRole('heading', { name: 'Folded study / cube' })).toBeVisible();
  await page.goto('/');

  await page.getByRole('link', { name: 'New project' }).click();
  await page.getByLabel('Project name').fill('Pocket journal');
  await page.getByRole('radio', { name: /Book Studio/ }).check();
  await page.getByRole('button', { name: 'Create project' }).click();
  await expect(page.getByRole('heading', { name: 'Pocket journal' })).toBeVisible();
  await expect(page.getByText('Sample review · not calculated')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Save unavailable' })).toBeDisabled();
  await expect(page.getByRole('button', { name: 'Zoom out (illustrative only)' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Zoom in (illustrative only)' })).toBeVisible();
  await page.screenshot({ path: 'test-results/visual/book-workspace-desktop.png', fullPage: true });
});

test('studio workspace navigation keeps sample content explicitly nonfunctional', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  await page.setViewportSize({ width: 1440, height: 960 });
  await page.goto('/#/workspace/p1/paper');
  await page.screenshot({ path: 'test-results/visual/paper-workspace-desktop.png', fullPage: true });
  await expect(page.getByRole('img', { name: /Static sample unfolded paper cube/ })).toBeVisible();
  await page.getByRole('button', { name: 'Materials', exact: true }).click();
  await expect(page.getByText('No material estimate is being calculated')).toBeVisible();
  await page.getByRole('link', { name: 'Design review' }).click();
  await expect(page.getByRole('heading', { name: 'Design review', level: 1 })).toBeVisible();
  await expect(page.getByText('Export eligibility is unknown')).toBeVisible();
  await page.getByRole('link', { name: 'Instructions' }).click();
  await expect(page.getByText('Sample steps · not generated')).toBeVisible();
  await page.getByRole('link', { name: 'Export preview' }).click();
  await expect(page.getByRole('heading', { name: 'Nothing will be downloaded' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Generate export unavailable' })).toBeDisabled();

  await page.goto('/#/workspace/p3/brick');
  await page.getByRole('button', { name: 'Properties', exact: true }).click();
  await expect(page.getByText('Connections not checked')).toBeVisible();
  await page.getByRole('link', { name: 'Design review' }).click();
  await expect(page.getByText('Connections have not been checked')).toBeVisible();

  await page.goto('/#/workspace/p2/book');
  await page.getByRole('button', { name: 'Properties', exact: true }).click();
  await expect(page.getByText('Binding fit not checked')).toBeVisible();
  await page.getByRole('link', { name: 'Design review' }).click();
  await expect(page.getByText('Binding fit has not been checked')).toBeVisible();
});

test('tablet and small-screen workspace retain a readable canvas and reachable inspector', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  await page.goto('/#/workspace/p3/brick');
  await page.setViewportSize({ width: 1024, height: 900 });
  await expect(page.getByRole('button', { name: 'Show workspace properties' })).toBeVisible();
  await expect(page.locator('.inspector')).toBeHidden();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();

  await page.setViewportSize({ width: 900, height: 900 });
  await expect(page.getByRole('img', { name: /Sample garden kiosk/ })).toBeVisible();
  const tabletCanvas = await page.locator('.canvas').boundingBox();
  const expectSeparateCanvasLabels = async () => {
    const label = await page.locator('.brick-scene-label').boundingBox();
    const controls = await page.locator('.canvas-controls').boundingBox();
    expect(label).not.toBeNull();
    expect(controls).not.toBeNull();
    expect(label!.y + label!.height).toBeLessThanOrEqual(controls!.y);
  };
  await expectSeparateCanvasLabels();
  await expect(page.locator('.inspector')).toBeHidden();
  const tabletPanelToggle = page.getByRole('button', { name: 'Show workspace properties' });
  await tabletPanelToggle.click();
  await expect(page.getByRole('complementary', { name: 'Workspace inspector' })).toBeVisible();
  await page.screenshot({ path: 'test-results/visual/brick-workspace-tablet.png', fullPage: true });
  await expect(page).toHaveScreenshot('brick-workspace-tablet.png', { fullPage: true });
  expect(tabletCanvas?.width).toBeGreaterThan((await page.locator('.inspector').boundingBox())?.width ?? 0);
  await expect(page.getByRole('button', { name: 'Hide workspace properties' })).toHaveAttribute('aria-expanded', 'true');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  await page.getByRole('button', { name: 'Hide workspace properties' }).click();
  await expect(page.locator('.inspector')).toBeHidden();

  await page.setViewportSize({ width: 390, height: 844 });
  await expectSeparateCanvasLabels();
  await expect(page.getByRole('img', { name: /Sample garden kiosk/ })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Show workspace properties' })).toBeVisible();
  await page.getByRole('button', { name: 'Show workspace properties' }).click();
  await expect(page.getByRole('complementary', { name: 'Workspace inspector' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Review', exact: true })).toBeVisible();
  for (const control of [
    page.getByRole('link', { name: 'Design', exact: true }),
    page.getByRole('button', { name: 'Place' }),
    page.getByRole('button', { name: 'Hide workspace properties' }),
    page.getByRole('button', { name: 'Review', exact: true }),
    page.getByRole('button', { name: 'Zoom out (illustrative only)' }),
    page.getByRole('link', { name: 'Preview export' }),
  ]) {
    expect((await control.boundingBox())?.height).toBeGreaterThanOrEqual(44);
  }
  await page.screenshot({ path: 'test-results/visual/brick-workspace-small.png', fullPage: true });
  await expect(page).toHaveScreenshot('brick-workspace-small.png', { fullPage: true });
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();

  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Your projects' })).toBeVisible();
  await expect(page.getByRole('searchbox', { name: 'Search projects by name' })).toBeVisible();
  const signIn = page.getByRole('button', { name: 'Sign in or manage your account' });
  await expect(signIn).toBeVisible();
  expect((await signIn.boundingBox())?.height).toBeGreaterThanOrEqual(44);
  expect(await signIn.evaluate((button) => getComputedStyle(button).whiteSpace)).toBe('nowrap');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  expect((await page.getByRole('searchbox', { name: 'Search projects by name' }).boundingBox())?.height).toBeGreaterThanOrEqual(44);
  expect((await page.getByRole('button', { name: 'Delete Folded study / cube' }).boundingBox())?.height).toBeGreaterThanOrEqual(44);
  await page.screenshot({ path: 'test-results/visual/dashboard-small.png', fullPage: true });
  await page.getByRole('link', { name: 'New project' }).click();
  await expect(page.getByRole('heading', { name: 'Start a project' })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  await page.screenshot({ path: 'test-results/visual/create-project-small.png', fullPage: true });
});

test('keyboard focus is visible and key text/control colors meet 4.5:1 contrast', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  await page.goto('/');
  await page.keyboard.press('Tab');
  const skipLink = page.getByRole('link', { name: 'Skip to main content' });
  await expect(skipLink).toBeFocused();
  await expect(skipLink).toBeVisible();
  await page.keyboard.press('Enter');
  const main = page.locator('#main-content');
  await expect(main).toBeFocused();
  expect(await main.evaluate((element) => getComputedStyle(element).outlineWidth)).toBe('3px');

  await page.goto('/#/workspace/p1/paper');
  const colors = await page.evaluate(() => {
    const read = (selector: string, backgroundSelector = selector) => {
      const style = getComputedStyle(document.querySelector(selector)!);
      const background = getComputedStyle(document.querySelector(backgroundSelector)!);
      return { foreground: style.color, background: background.backgroundColor };
    };
    return {
      primary: read('.button--primary'),
      warning: read('.finding-marker'),
      bodyText: read('h1', 'body'),
      prototypeWarning: read('.prototype-note'),
    };
  });
  for (const pair of Object.values(colors)) expect(contrastRatio(pair.foreground, pair.background)).toBeGreaterThanOrEqual(4.5);

  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/#/workspace/p1/paper');
  await page.reload();
  await page.evaluate(() => (document.activeElement as HTMLElement | null)?.blur());
  let propertyToggleReachedByTab = false;
  const tabSequence: string[] = [];
  for (let index = 0; index < 14; index += 1) {
    const active = await page.evaluate(() => ({
      isPanelToggle: document.activeElement?.classList.contains('panel-shortcut') ?? false,
      description: `${document.activeElement?.tagName ?? 'none'} ${document.activeElement?.getAttribute('aria-label') ?? document.activeElement?.textContent?.trim().slice(0, 24) ?? ''}`,
    }));
    tabSequence.push(active.description);
    if (active.isPanelToggle) {
      propertyToggleReachedByTab = true;
      break;
    }
    await page.keyboard.press('Tab');
  }
  expect(propertyToggleReachedByTab, tabSequence.join(' → ')).toBeTruthy();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('button', { name: 'Hide workspace properties' })).toHaveAttribute('aria-expanded', 'true');
  await expect(page.getByRole('complementary', { name: 'Workspace inspector' })).toBeVisible();

  await page.goto('/');
  await page.getByRole('button', { name: 'Delete Folded study / cube' }).click();
  const destructive = await page.locator('.button--danger').evaluate((element) => {
    const style = getComputedStyle(element);
    return { foreground: style.color, background: style.backgroundColor };
  });
  expect(contrastRatio(destructive.foreground, destructive.background)).toBeGreaterThanOrEqual(4.5);
});

test('keyboard-only project creation reaches, selects, and submits the studio form', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  await page.goto('/#/new');

  const projectName = page.getByRole('textbox', { name: 'Project name' });
  let projectNameReached = false;
  const nameTabSequence: string[] = [];
  for (let index = 0; index < 24; index += 1) {
    const active = await page.evaluate(() => document.activeElement?.id ?? document.activeElement?.tagName ?? 'none');
    nameTabSequence.push(active);
    if (active === 'project-name') {
      projectNameReached = true;
      break;
    }
    await page.keyboard.press('Tab');
  }
  expect(projectNameReached, nameTabSequence.join(' → ')).toBeTruthy();
  await projectName.pressSequentially('Keyboard project');

  await page.keyboard.press('Tab');
  const paper = page.getByRole('radio', { name: /Paper Studio/ });
  const book = page.getByRole('radio', { name: /Book Studio/ });
  await expect(paper).toBeFocused();
  await page.keyboard.press('ArrowRight');
  await expect(book).toBeFocused();
  await expect(book).toBeChecked();

  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: 'Cancel' })).toBeFocused();
  await page.keyboard.press('Tab');
  const submit = page.getByRole('button', { name: 'Create project' });
  await expect(submit).toBeFocused();
  await page.keyboard.press('Enter');

  await expect(page.getByRole('heading', { name: 'Keyboard project' })).toBeVisible();
  await expect(page.getByText('Sample review · not calculated')).toBeVisible();
});

test('keyboard-only delete confirmation supports Escape and restores trigger focus', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  await page.goto('/');

  const deleteTrigger = page.getByRole('button', { name: 'Delete Folded study / cube' });
  let deleteReached = false;
  const tabSequence: string[] = [];
  for (let index = 0; index < 48; index += 1) {
    const active = await page.evaluate(() => ({
      label: document.activeElement?.getAttribute('aria-label') ?? document.activeElement?.textContent?.trim().slice(0, 32) ?? 'none',
      isDelete: document.activeElement?.getAttribute('aria-label') === 'Delete Folded study / cube',
    }));
    tabSequence.push(active.label);
    if (active.isDelete) {
      deleteReached = true;
      break;
    }
    await page.keyboard.press('Tab');
  }
  expect(deleteReached, tabSequence.join(' → ')).toBeTruthy();
  await page.keyboard.press('Enter');

  const dialog = page.getByRole('dialog', { name: 'Delete Folded study / cube?' });
  await expect(dialog).toBeVisible();
  await expect(page.getByRole('button', { name: 'Keep project' })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(dialog).not.toBeVisible();
  await expect(deleteTrigger).toBeFocused();
});

test('primary prototype routes produce no browser console or page errors', async ({ page }) => {
  await mockHealthForFrontendOnlyTest(page);
  const errors: string[] = [];
  page.on('console', (message) => {
    // A signed-out session check legitimately returns 401 in a clean browser.
    if (message.type() === 'error' && !(new URL(message.location().url || 'http://localhost').pathname === '/api/v1/auth/session'
      && message.text().includes('401'))) errors.push(`console: ${message.text()}`);
  });
  page.on('pageerror', (error) => errors.push(`page: ${error.message}`));

  for (const route of [
    '/',
    '/#/new',
    '/#/workspace/p1/paper',
    '/#/workspace/p2/book',
    '/#/workspace/p3/brick',
    '/#/materials/p1/paper',
    '/#/materials/p2/book',
    '/#/materials/p3/brick',
    '/#/validation/p1/paper',
    '/#/validation/p2/book',
    '/#/validation/p3/brick',
    '/#/instructions/p1/paper',
    '/#/instructions/p2/book',
    '/#/instructions/p3/brick',
    '/#/export/p1/paper',
    '/#/export/p2/book',
    '/#/export/p3/brick',
  ]) {
    await page.goto(route);
    await expect(page.locator('#main-content')).toBeVisible();
  }
  expect(errors).toEqual([]);
});
