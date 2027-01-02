import AxeBuilder from '@axe-core/playwright';
import { expect } from '@playwright/test';
import { paceAuthRequests, test } from './auth-pacing';
import type { APIRequestContext } from '@playwright/test';
import { captureVisual } from './visual-capture';

const MAILPIT = 'http://127.0.0.1:8025';
const verificationLink = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/verify-email\?token=([A-Za-z0-9_-]{43})/;

async function verificationToken(request: APIRequestContext, email: string) {
  const deadline = Date.now() + 30_000;
  while (Date.now() < deadline) {
    const list = await request.get(`${MAILPIT}/api/v1/messages?start=0&limit=100`);
    if (list.ok()) {
      const mailbox = await list.json() as { messages?: Array<{ ID: string; Subject: string; To?: Array<{ Address: string }> }> };
      const message = mailbox.messages?.find((item) => item.Subject === 'Verify your MAKERVERSE account'
        && item.To?.some((recipient) => recipient.Address.toLowerCase() === email.toLowerCase()));
      if (message) {
        const raw = await request.get(`${MAILPIT}/api/v1/message/${encodeURIComponent(message.ID)}/raw`);
        const token = verificationLink.exec(await raw.text())?.[1];
        if (token) return token;
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error('Disposable verification message did not arrive.');
}

async function downloadBytes(download: import('@playwright/test').Download) {
  const stream = await download.createReadStream();
  if (!stream) throw new Error('Expected a completed browser download stream.');
  const chunks: Buffer[] = [];
  for await (const chunk of stream) chunks.push(Buffer.from(chunk));
  return Buffer.concat(chunks);
}

test('Brick restores a saved configuration as a new revision', async ({ page, request }) => {
  const email = `brick-restore-${crypto.randomUUID()}@example.invalid`;
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(`Brick-${crypto.randomUUID()}!`);
  await page.getByRole('button', { name: 'Create account' }).click();
  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.goto('/#/brick-calculation');
  await page.getByRole('button', { name: 'New classic design' }).click();
  await page.locator('.brick-part-picker').getByRole('button', { name: /unit/ }).click();
  await page.getByRole('button', { name: 'Add selected part' }).click();
  await page.getByRole('button', { name: 'Calculate Brick design' }).click();
  await page.getByRole('button', { name: 'Save as Brick project' }).click();
  const idInput = page.getByLabel('Brick project ID');
  await expect(idInput).toHaveValue(/^[0-9a-f-]{36}$/);
  const id = await idInput.inputValue();
  const stale = await page.context().newPage();
  await stale.goto('/#/brick-calculation');
  await stale.getByLabel('Brick project ID').fill(id);
  await stale.getByLabel('Brick revision number').fill('1');
  await stale.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(stale.getByText(/Opened revision 1 using/)).toBeVisible();
  const quantity = page.getByLabel(/Available quantity for unit/);
  await quantity.fill('2');
  await page.getByRole('button', { name: 'Calculate Brick design' }).click();
  const secondRevision = page.waitForResponse(response => response.request().method() === 'POST'
    && response.url().endsWith(`/api/v1/brick/saved-configurations/${id}/revisions`));
  await page.getByRole('button', { name: 'Save new revision (current 1)' }).click();
  const second = await secondRevision;
  expect(second.status()).toBe(200);
  expect((await second.json()).configuration.inventory).toEqual([
    { partCode: 'unit', color: 'red', availableQuantity: 2 },
  ]);
  await expect(page.getByText(`Saved project ${id}, revision 2.`)).toBeVisible();
  await stale.getByLabel(/Available quantity for unit/).fill('3');
  await stale.getByRole('button', { name: 'Calculate Brick design' }).click();
  await stale.getByRole('button', { name: 'Save new revision (current 1)' }).click();
  const recovery = stale.getByRole('region', { name: 'Revision conflict recovery' });
  await recovery.getByRole('button', { name: 'Review latest revision' }).click();
  await expect(recovery.getByText(/1 placement ·/)).toBeVisible();
  await recovery.getByRole('button', { name: 'Keep draft' }).click();
  await expect(stale.getByLabel(/Available quantity for unit/)).toHaveValue('3');
  await recovery.getByRole('button', { name: 'Review latest revision' }).click();
  await recovery.getByRole('button', { name: 'Replace draft with saved revision' }).click();
  await expect(stale.getByLabel(/Available quantity for unit/)).toHaveValue('2');
  await stale.close();
  await page.getByLabel('Brick revision number').fill('1');
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(quantity).toHaveValue('');
  await page.getByRole('button', { name: 'Restore as new revision' }).click();
  await expect(page.getByText('Restored Brick revision 1 as revision 3.')).toBeVisible();
  await page.reload();
  await idInput.fill(id);
  await page.getByLabel('Brick revision number').fill('3');
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(page.getByText(/Opened revision 3 using/)).toBeVisible();
  await expect(quantity).toHaveValue('');
  await page.getByLabel('Brick revision number').fill('2');
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(page.getByText(/Opened revision 2 using/)).toBeVisible();
  await expect(quantity).toHaveValue('2');
});

test('authenticated Brick calculation derives, explicitly saves and reopens an owner-scoped revision', async ({ page, request, browser }) => {
  test.setTimeout(180_000);
  let brickSavePosts = 0;
  page.on('request', (requestEvent) => {
    if (requestEvent.url().includes('/api/v1/brick/saved-configurations') && requestEvent.method() === 'POST') {
      brickSavePosts += 1;
    }
  });
  const unauthenticated = await page.request.post('/api/v1/brick/calculations', {
    data: { configuration: { studio: 'BRICK', catalogueVersion: 1, placements: [], inventory: [] } },
  });
  expect(unauthenticated.status()).toBe(401);

  await page.goto('/#/brick-calculation');
  await expect(page.getByRole('heading', { name: 'Sign in to calculate a Brick design' })).toBeVisible();
  await page.getByRole('link', { name: 'Sign in' }).click();

  const email = `wp10-brick-${crypto.randomUUID()}@example.invalid`;
  const password = 'Makerverse-Brick-E2E-20261213!';
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.getByRole('link', { name: 'Calculate a Brick design' }).click();
  await expect(page.getByRole('heading', { name: 'Brick calculation' })).toBeVisible();

  const templates = page.getByRole('region', { name: 'Studio templates' });
  await templates.getByLabel('Template name').fill('house');
  await templates.getByRole('button', { name: 'Suggest' }).click();
  await expect(templates.getByText(/red unit and plate2 parts/)).toBeVisible();
  await templates.getByLabel('I have reviewed these parameters').check();
  await templates.getByLabel('Template name').fill('tower');
  await templates.getByRole('button', { name: 'Suggest' }).click();
  await expect(templates.getByLabel('I have reviewed these parameters')).not.toBeChecked();
  await expect(templates.getByRole('button', { name: 'Confirm and apply' })).toBeDisabled();
  await templates.getByLabel('Template name').fill('house');
  await templates.getByRole('button', { name: 'Suggest' }).click();
  await templates.getByLabel('I have reviewed these parameters').check();
  await templates.getByRole('button', { name: 'Confirm and apply' }).click();
  await expect(page.getByRole('button', { name: 'New classic design' })).toBeDisabled();
  await expect(page.locator('.brick-part-picker').getByRole('button', { name: /plate2/ })).toBeVisible();
  for (const demo of ['House', 'Bridge', 'Tower']) {
    await page.getByRole('button', { name: `Load ${demo} demo` }).click();
    await expect(page.getByRole('img', { name: /Isometric preview of [1-9]/ })).toBeVisible();
    await page.getByRole('button', { name: 'Calculate Brick design' }).click();
    await expect(page.getByRole('region', { name: 'Calculation results' }).getByRole('status')).toContainText('Digital design ready');
    await expect(page.getByRole('button', { name: 'Download parts CSV' })).toHaveCount(0);
  }
  await page.getByRole('button', { name: 'Start empty design' }).click();
  await expect(page.getByRole('button', { name: 'Calculate Brick design' })).toBeDisabled();
  await page.locator('.brick-part-picker').getByRole('button', { name: /plate2/ }).click();
  await page.getByRole('button', { name: 'Add selected part' }).click();
  await page.locator('.brick-selection-controls').getByLabel('Rotation').selectOption('90');
  await expect(page.getByRole('img', { name: 'Isometric preview of 1 placements' })).toBeVisible();
  const position = async (axis: string, value: string) => {
    const input = page.locator('.brick-selection-controls').getByLabel(axis + ' position');
    await input.fill(value); await input.press('Enter');
  };
  await position('X', '7');
  await expect(page.locator('.brick-preview svg title')).toContainText('plate2 red at 7,');
  await page.getByRole('button', { name: 'Start empty design' }).click();
  await page.locator('.brick-part-picker').getByRole('button', { name: /unit/ }).click();
  await page.getByRole('button', { name: 'Add selected part' }).click();
  await position('X', '0'); await position('Y', '0');

  await page.getByLabel('Available quantity for unit / red (leave blank if unknown)').fill('0');
  await page.getByRole('button', { name: 'Add selected part' }).click();
  await position('X', '1'); await position('Y', '0');
  await page.getByRole('button', { name: 'Add selected part' }).click();
  await position('Z', '1'); await position('X', '0'); await position('Y', '0');
  await page.getByRole('button', { name: 'Calculate Brick design' }).click();

  const results = page.getByRole('region', { name: 'Calculation results' });
  await expect(results).toBeVisible();
  await expect(results.getByRole('heading', { name: 'Stage 1' })).toBeVisible();
  await expect(results.getByRole('heading', { name: 'Stage 2' })).toBeVisible();
  await expect(results.getByText('SHORTAGE')).toBeVisible();
  await expect(page.getByText('Stages are a digital presentation sequence, not physically validated assembly instructions.')).toBeVisible();

  const saveResponse = page.waitForResponse((response) => response.url().includes('/api/v1/brick/saved-configurations')
    && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Save as Brick project' }).click();
  const savedResponse = await saveResponse;
  expect(savedResponse.status()).toBe(201);
  expect(brickSavePosts).toBe(1);
  const saved = await savedResponse.json() as {
    projectId: string; revisionVersion: number; configuration: { catalogueRelease: string; catalogueVersion: number };
  };
  expect(saved.revisionVersion).toBe(1);
  expect(saved.configuration.catalogueRelease).toBe('T10-GENERIC-CANDIDATE-1');
  expect(saved.configuration.catalogueVersion).toBe(1);
  await expect(page.getByText(`Saved project ${saved.projectId}, revision 1.`)).toBeVisible();

  const csvDownload = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Download parts CSV' }).click();
  expect((await csvDownload).suggestedFilename()).toBe(`makerverse-brick-${saved.projectId}-r1.csv`);
  const pdfDownload = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Download stage PDF' }).click();
  expect((await pdfDownload).suggestedFilename()).toBe(`makerverse-brick-${saved.projectId}-r1.pdf`);
  expect(brickSavePosts).toBe(1);


  const saveAdditionalProject = async (x: number) => page.evaluate(async (coordinate) => {
    const csrfResponse = await fetch('/api/v1/auth/csrf',
      { credentials: 'same-origin', cache: 'no-store' });
    if (!csrfResponse.ok) return { status: csrfResponse.status, projectId: '' };
    const csrf = await csrfResponse.json() as { csrfToken: string };
    const response = await fetch('/api/v1/brick/saved-configurations', {
      method: 'POST', credentials: 'same-origin', cache: 'no-store',
      headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf.csrfToken },
      body: JSON.stringify({ configuration: { studio: 'BRICK', catalogueVersion: 1, inventory: [],
        placements: [{ placementId: crypto.randomUUID(), partCode: 'unit', color: 'red',
          x: coordinate, y: 0, z: 0, rotationCode: '0' }] } }),
    });
    const body = await response.json() as { projectId?: string };
    return { status: response.status, projectId: body.projectId ?? '' };
  }, x);
  const secondSaved = await saveAdditionalProject(10);
  const thirdSaved = await saveAdditionalProject(20);
  expect(secondSaved.status).toBe(201);
  expect(thirdSaved.status).toBe(201);

  const unauthenticatedPostStatus = await page.evaluate(async () => (await fetch('/api/v1/auth/logout', {
    method: 'POST', credentials: 'same-origin', headers: { 'Content-Type': 'application/json' }, body: '{}',
  })).status);
  expect(unauthenticatedPostStatus).toBe(403);
  await page.getByRole('textbox', { name: 'Brick project ID' }).fill(saved.projectId);
  await page.getByRole('spinbutton', { name: 'Brick revision number' }).fill('1');
  const reopenResponse = page.waitForResponse((response) => response.url().includes(
    `/api/v1/brick/saved-configurations/${saved.projectId}/revisions/1`) && response.request().method() === 'GET');
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  expect((await reopenResponse).status()).toBe(200);
  await expect(page.getByText('Opened revision 1 using T10-GENERIC-CANDIDATE-1.', { exact: true })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Calculation results' }).getByRole('heading', { name: 'Stage 2' })).toBeVisible();
  const secondRevisionResponse = page.waitForResponse((response) => response.url().endsWith(
    `/api/v1/brick/saved-configurations/${saved.projectId}/revisions`) && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Save new revision (current 1)' }).click();
  expect((await secondRevisionResponse).status()).toBe(200);
  await expect(page.getByText(`Saved project ${saved.projectId}, revision 2.`)).toBeVisible();

  const foreignContext = await browser.newContext();
  await paceAuthRequests(foreignContext);
  let listingOwnerContext: import('@playwright/test').BrowserContext | undefined;
  let listingOwnerPage: import('@playwright/test').Page | undefined;
  try {
    const foreignPage = await foreignContext.newPage();
    await foreignPage.goto('/#/auth');
    const foreignEmail = `wp10-brick-foreign-${crypto.randomUUID()}@example.invalid`;
    await foreignPage.getByRole('button', { name: 'Create an account' }).click();
    await foreignPage.getByLabel('Email address').fill(foreignEmail);
    await foreignPage.getByLabel('Password').fill(password);
    await foreignPage.getByRole('button', { name: 'Create account' }).click();
    await expect(foreignPage.getByRole('status')).toContainText('If this address can be registered');
    const foreignToken = await verificationToken(request, foreignEmail);
    await foreignPage.goto(`/#/verify-email?token=${encodeURIComponent(foreignToken)}`);
    await foreignPage.getByRole('button', { name: 'Verify email' }).click();
    await expect(foreignPage.getByRole('heading', { name: 'Your account' })).toBeVisible();
    const foreignReadStatus = await foreignPage.evaluate(async (path) => {
      const response = await fetch(path, { credentials: 'same-origin', cache: 'no-store' });
      return response.status;
    }, `/api/v1/brick/saved-configurations/${saved.projectId}/revisions/1`);
    expect(foreignReadStatus).toBe(404);

    const ownerContext = await browser.newContext({ storageState: await page.context().storageState() });
    await paceAuthRequests(ownerContext);
    listingOwnerContext = ownerContext;
    const ownerPage = await ownerContext.newPage();
    await ownerPage.setViewportSize({ width: 1440, height: 960 });
    listingOwnerPage = ownerPage;
      const expectedProjectIds = new Set([saved.projectId, secondSaved.projectId, thirdSaved.projectId]);
      let listingRequestObserved = false;
      await ownerPage.route('**/api/v1/projects**', async (route) => {
        listingRequestObserved = true;
        await new Promise((resolve) => setTimeout(resolve, 350));
        await route.continue();
      });
      await ownerPage.goto('/#/projects');
      const initialListingResponse = ownerPage.waitForResponse((response) => response.url().includes('/api/v1/projects?')
        && !new URL(response.url()).searchParams.has('cursor'));
      await ownerPage.getByRole('link', { name: 'View saved projects' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Your saved projects' })).toBeVisible();
      await expect(ownerPage.getByRole('status').filter({ hasText: 'Loading saved projects' })).toBeVisible();
      const savedList = ownerPage.getByRole('list', { name: 'Saved projects' });
      await expect(savedList.getByRole('listitem')).toHaveCount(2);
      const initialListing = await initialListingResponse;
      expect(initialListing.status()).toBe(200);
      const initialListingBody = await initialListing.json() as { nextCursor: string | null };
      expect(initialListingBody.nextCursor).toBeTruthy();
      const ownerCursor = initialListingBody.nextCursor!;
      expect(listingRequestObserved).toBe(true);
      await ownerPage.unroute('**/api/v1/projects**');
      const firstUiIds = await savedList.locator('li').evaluateAll((rows) => rows.map((row) => row.getAttribute('data-project-id')));
      await expect(ownerPage.getByRole('navigation', { name: 'Saved project pages' }).getByText('Page 1')).toBeVisible();
      await ownerPage.getByRole('navigation', { name: 'Saved project pages' }).getByRole('button', { name: 'Next' }).click();
      await expect(savedList.getByRole('listitem')).toHaveCount(1);
      const secondUiIds = await savedList.locator('li').evaluateAll((rows) => rows.map((row) => row.getAttribute('data-project-id')));
      expect(new Set([...firstUiIds, ...secondUiIds])).toEqual(expectedProjectIds);
      expect(new Set([...firstUiIds, ...secondUiIds]).size).toBe(3);
      await expect(ownerPage.getByRole('navigation', { name: 'Saved project pages' }).getByText('Page 2')).toBeVisible();
      for (const viewport of [{ width: 390, height: 844 }, { width: 900, height: 900 }, { width: 1440, height: 960 }]) {
        await ownerPage.setViewportSize(viewport);
        await expect(savedList.getByRole('listitem')).toHaveCount(1);
        await expect(ownerPage.getByRole('navigation', { name: 'Saved project pages' }).getByText('Page 2')).toBeVisible();
        expect(await ownerPage.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
        await captureVisual(ownerPage, viewport.width === 1440 ? 'project-list-page-2' : `project-list-page-2-${viewport.width}`);
      }
      await expect(ownerPage.getByLabel('Search saved projects by name')).toBeVisible();

      const shellForm = ownerPage.getByRole('form', { name: 'Create project shell' });
      await shellForm.getByLabel('Project name', { exact: true }).fill('Dashboard shell journey');
      await shellForm.getByLabel('Studio').selectOption('BOOK');
      const shellResponse = ownerPage.waitForResponse((response) => response.url().endsWith('/api/v1/project-shells')
        && response.request().method() === 'POST');
      await ownerPage.getByRole('button', { name: 'Create project shell' }).click();
      const shellCreated = await shellResponse;
      expect(shellCreated.status()).toBe(201);
      const shellId = (await shellCreated.json() as { id: string }).id;
      await expect(ownerPage.getByRole('status').filter({ hasText: 'Project shell created' })).toBeVisible();
      await expect(savedList.getByText('Dashboard shell journey')).toBeVisible();
      await expect(savedList.getByText('Project shell · not started')).toBeVisible();
      await expect(ownerPage).toHaveURL(/mode=live/);
      const listingAxe = await new AxeBuilder({ page: ownerPage })
        .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
      expect(listingAxe.violations.map(({ id, impact }) => ({ id, impact }))).toEqual([]);

      await ownerPage.route(`**/api/v1/projects/${shellId}`, async (route) => {
        await new Promise((resolve) => setTimeout(resolve, 300));
        await route.continue();
      });
      const detailResponse = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${shellId}`));
      await savedList.getByRole('link', { name: 'Dashboard shell journey' }).click();
      await expect(ownerPage.getByRole('status').filter({ hasText: 'Loading project details' })).toBeVisible();
      expect((await detailResponse).status()).toBe(200);
      await expect(ownerPage.getByRole('heading', { name: 'Dashboard shell journey' })).toBeVisible();
      await expect(ownerPage.getByText('Project shell · not started')).toBeVisible();
      await expect(ownerPage.getByText('Book Studio', { exact: true })).toBeVisible();
      for (const viewport of [{ width: 390, height: 844 }, { width: 900, height: 900 }, { width: 1440, height: 960 }]) {
        await ownerPage.setViewportSize(viewport);
        await expect(ownerPage.getByText('Project shell · not started')).toBeVisible();
        await expect(ownerPage.getByRole('link', { name: 'Back to saved projects' })).toBeVisible();
        expect(await ownerPage.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
        await captureVisual(ownerPage, viewport.width === 1440 ? 'project-detail' : `project-detail-${viewport.width}`);
      }
      const detailAxe = await new AxeBuilder({ page: ownerPage })
        .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
      expect(detailAxe.violations.map(({ id, impact }) => ({ id, impact }))).toEqual([]);
      await ownerPage.unroute(`**/api/v1/projects/${shellId}`);
      await ownerPage.getByRole('link', { name: 'Back to saved projects' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Your saved projects' })).toBeVisible();

      await ownerPage.route(`**/api/v1/projects/${shellId}`, async (route) => route.fulfill({
        status: 404, contentType: 'application/problem+json', body: JSON.stringify({ code: 'PROJECT_NOT_FOUND', detail: 'private-owner-data' }),
      }));
      const notFoundResponse = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${shellId}`));
      await ownerPage.getByRole('link', { name: 'Dashboard shell journey' }).click();
      expect((await notFoundResponse).status()).toBe(404);
      await expect(ownerPage.getByRole('heading', { name: 'Project not found' })).toBeVisible();
      await expect(ownerPage.getByRole('alert')).not.toContainText('private-owner-data');
      await ownerPage.unroute(`**/api/v1/projects/${shellId}`);

      const expiredDetailId = crypto.randomUUID();
      await ownerPage.route(`**/api/v1/projects/${expiredDetailId}`, async (route) => route.fulfill({
        status: 401, contentType: 'application/problem+json', body: JSON.stringify({ code: 'UNAUTHORIZED' }),
      }));
      const unauthorizedDetail = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${expiredDetailId}`));
      await ownerPage.evaluate((id) => { window.location.hash = `#/projects/${id}?mode=live`; }, expiredDetailId);
      expect((await unauthorizedDetail).status()).toBe(401);
      await expect(ownerPage.getByRole('alert').getByText('Your session expired')).toBeVisible();
      await expect(ownerPage.getByRole('alert').getByRole('link', { name: 'Sign in again' })).toBeVisible();
      await ownerPage.unroute(`**/api/v1/projects/${expiredDetailId}`);

      let detailRetry = 0;
      const retryDetailId = crypto.randomUUID();
      await ownerPage.route(`**/api/v1/projects/${retryDetailId}`, async (route) => {
        detailRetry += 1;
        if (detailRetry === 1) {
          await route.fulfill({ status: 503, contentType: 'application/problem+json',
            body: JSON.stringify({ code: 'SERVICE_UNAVAILABLE', detail: 'must-not-be-shown-secret' }) });
        } else await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({
          id: retryDetailId, studio: 'BOOK', name: 'Retry success', createdAt: '2026-12-14T09:00:00Z',
          updatedAt: '2026-12-14T09:00:00Z', lifecycleState: 'NOT_STARTED', metadataVersion: 1,
        }) });
      });
      const retryDetail = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${retryDetailId}`));
      await ownerPage.evaluate((id) => { window.location.hash = `#/projects/${id}?mode=live`; }, retryDetailId);
      expect((await retryDetail).status()).toBe(503);
      const detailError = ownerPage.getByRole('alert');
      await expect(detailError.getByRole('heading', { name: 'Project details could not be loaded' })).toBeVisible();
      await expect(detailError).not.toContainText('must-not-be-shown-secret');
      const successfulRetry = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${retryDetailId}`));
      await detailError.getByRole('button', { name: 'Retry' }).click();
      expect((await successfulRetry).status()).toBe(200);
      await expect(ownerPage.getByRole('heading', { name: 'Retry success' })).toBeVisible();
      await ownerPage.unroute(`**/api/v1/projects/${retryDetailId}`);

      await foreignPage.goto('/#/projects');
      await foreignPage.getByRole('link', { name: 'View saved projects' }).click();
      await expect(foreignPage.getByRole('heading', { name: 'Your saved projects' })).toBeVisible();
      await expect(foreignPage.getByRole('heading', { name: 'No saved projects yet' })).toBeVisible();
      await expect(foreignPage.getByRole('list', { name: 'Saved projects' })).toHaveCount(0);
      await foreignPage.setViewportSize({ width: 390, height: 844 });
      expect(await foreignPage.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
      await captureVisual(foreignPage, 'projects-authenticated-empty');
      const foreignCursorStatus = await foreignPage.evaluate(async (cursor) => {
        const response = await fetch(`/api/v1/projects?sort=updatedAt&direction=desc&limit=2&cursor=${encodeURIComponent(cursor)}`,
          { credentials: 'same-origin', cache: 'no-store' });
        return response.status;
      }, ownerCursor);
      expect(foreignCursorStatus).toBe(400);

      await ownerPage.goto(`/#/projects/${saved.projectId}?mode=live`);
      await expect(ownerPage.getByRole('heading', { name: 'Brick design' })).toBeVisible();
      await ownerPage.getByRole('button', { name: 'Rename project' }).click();
      await ownerPage.getByLabel('Project name').fill('Brick study renamed');
      const renameResponse = ownerPage.waitForResponse((response) => response.url().endsWith(
        `/api/v1/projects/${saved.projectId}`) && response.request().method() === 'PATCH');
      await ownerPage.getByRole('button', { name: 'Save name' }).click();
      expect((await renameResponse).status()).toBe(200);
      await expect(ownerPage.getByRole('status')).toContainText('Project name updated. No design revision was created.');

      await ownerPage.getByRole('link', { name: 'Back to saved projects' }).click();
      await ownerPage.goto(`/#/projects/${saved.projectId}?mode=live`);
      await expect(ownerPage.getByRole('heading', { name: 'Brick study renamed' })).toBeVisible();
      const historyResponse = ownerPage.waitForResponse((response) => response.url().endsWith(
        `/api/v1/brick/saved-configurations/${saved.projectId}/revisions`) && response.request().method() === 'GET');
      await ownerPage.getByRole('link', { name: 'View Brick revision history' }).click();
      const liveHistoryResponse = await historyResponse;
      expect(liveHistoryResponse.status()).toBe(200);
      const verifiedHistory = await liveHistoryResponse.json();
      await ownerPage.route(`**/api/v1/brick/saved-configurations/${saved.projectId}/revisions`, async (route) =>
        route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(verifiedHistory) }));
      await expect(ownerPage.getByRole('heading', { name: 'Revision history' })).toBeVisible();
      await captureVisual(ownerPage, 'brick-revision-history');
      const revisionHistory = ownerPage.getByRole('list', { name: 'Brick revisions' });
      await expect(revisionHistory.getByRole('listitem')).toHaveCount(2);
      const currentRevisionId = await revisionHistory.getByRole('listitem').first().locator('code').first().textContent();
      await expect(revisionHistory.getByRole('heading', { name: 'Revision 2' })).toBeVisible();
      await expect(revisionHistory.getByText('Current revision')).toHaveCount(1);
      await expect(revisionHistory.getByText('T10-GENERIC-CANDIDATE-1 · v1')).toHaveCount(2);
      await expect(revisionHistory.locator('code').filter({ hasText: /^[0-9a-f]{64}$/ })).toHaveCount(2);
      const historicalRevisionId = await revisionHistory.getByRole('listitem').nth(1).locator('code').first().textContent();
      const historicalResponse = ownerPage.waitForResponse((response) => response.url().endsWith(
        `/api/v1/brick/saved-configurations/${saved.projectId}/revisions/1`) && response.request().method() === 'GET');
      await revisionHistory.getByRole('link', { name: 'View revision 1' }).click();
      expect((await historicalResponse).status()).toBe(200);
      await expect(ownerPage.getByRole('heading', { name: 'Revision 1' })).toBeVisible();
      await expect(ownerPage.getByText('Historical revision · Read-only view')).toBeVisible();
      await expect(ownerPage.getByText('Viewing this retained revision does not restore or change the project.')).toBeVisible();
      await expect(ownerPage.getByText(historicalRevisionId ?? '', { exact: true })).toBeVisible();
      await expect(ownerPage.getByRole('list', { name: 'Saved placements' }).getByRole('listitem')).toHaveCount(3);
      await expect(ownerPage.getByRole('button', { name: /Save|Delete|Restore/i })).toHaveCount(0);
      await expect(ownerPage.getByRole('button', { name: /Download saved revision/ })).toHaveCount(0);
      const viewAxe = await new AxeBuilder({ page: ownerPage })
        .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
      expect(viewAxe.violations.map(({ id, impact }) => ({ id, impact }))).toEqual([]);
      const savesBeforeHistoricalRead = brickSavePosts;
      await ownerPage.getByRole('link', { name: 'Back to revision history' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Revision history' })).toBeVisible();
      const currentResponse = ownerPage.waitForResponse((response) => response.url().endsWith(
        `/api/v1/brick/saved-configurations/${saved.projectId}/revisions/2`) && response.request().method() === 'GET',
      { timeout: 15_000 });
      const currentRevisionLink = ownerPage.getByRole('link', { name: 'View revision 2' });
      await expect(currentRevisionLink).toHaveAttribute('href', `#/brick/projects/${saved.projectId}/revisions/2/${currentRevisionId}?mode=live`);
      await currentRevisionLink.click();
      await expect(ownerPage).toHaveURL(`${process.env.MAKERVERSE_TEST_WEB_ORIGIN ?? 'http://127.0.0.1:5173'}/#/brick/projects/${saved.projectId}/revisions/2/${currentRevisionId}?mode=live`);
      const liveCurrentResponse = await currentResponse;
      expect(liveCurrentResponse.status()).toBe(200);
      const verifiedCurrentRevision = await liveCurrentResponse.json();
      await expect(ownerPage.getByText('Current revision · Read-only view')).toBeVisible();
      await ownerPage.setViewportSize({ width: 390, height: 844 });
      await expect(ownerPage.getByRole('heading', { name: 'Revision 2' })).toBeVisible();
      expect(await ownerPage.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
      const historyBack = ownerPage.getByRole('link', { name: 'Back to revision history' });
      await historyBack.focus();
      await expect(historyBack).toBeFocused();
      await captureVisual(ownerPage, 'brick-current-readonly-mobile');
      await ownerPage.setViewportSize({ width: 1440, height: 960 });
      const savesBeforeExport = brickSavePosts;
      const csvResponse = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${saved.projectId}/exports`)
        && response.request().method() === 'POST');
      const csvDownloadEvent = ownerPage.waitForEvent('download');
      await ownerPage.getByRole('button', { name: 'Download saved revision CSV' }).click();
      const csvExportResponse = await csvResponse;
      expect(csvExportResponse.status()).toBe(200);
      const csvDownload = await csvDownloadEvent;
      expect(csvDownload.suggestedFilename()).toBe(`makerverse-brick-${saved.projectId}-r2.csv`);
      const csvArtifact = (await downloadBytes(csvDownload)).toString('utf8');
      expect(csvArtifact).toContain(`# projectId: ${saved.projectId}`);
      expect(csvArtifact).toContain(`# revisionId: ${currentRevisionId}`);
      expect(csvArtifact).toContain('# revisionVersion: 2');
      expect(csvArtifact).toContain('partId,description,color,requiredQuantity,availableQuantity,missingQuantity');
      const pdfResponse = ownerPage.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${saved.projectId}/exports`)
        && response.request().method() === 'POST');
      const pdfDownloadEvent = ownerPage.waitForEvent('download');
      await ownerPage.getByRole('button', { name: 'Download saved revision PDF' }).click();
      expect((await pdfResponse).status()).toBe(200);
      const pdfDownload = await pdfDownloadEvent;
      expect(pdfDownload.suggestedFilename()).toBe(`makerverse-brick-${saved.projectId}-r2.pdf`);
      const pdfArtifact = (await downloadBytes(pdfDownload)).toString('latin1');
      expect(pdfArtifact).toContain(`Project ID: ${saved.projectId}`);
      expect(pdfArtifact).toContain(`Revision ID: ${currentRevisionId}`);
      expect(pdfArtifact).toContain('Revision version: 2');
      expect(pdfArtifact).toContain('T10-GENERIC-CANDIDATE-1');
      expect(pdfArtifact).toContain('not physically validated');
      expect(brickSavePosts).toBe(savesBeforeExport);
      expect(brickSavePosts).toBe(savesBeforeHistoricalRead);
      await ownerPage.getByRole('link', { name: 'Back to revision history' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Revision history' })).toBeVisible();
      const currentViewPath = `/api/v1/brick/saved-configurations/${saved.projectId}/revisions/2`;
      await ownerPage.route(`**${currentViewPath}`, async (route) => route.fulfill({
        status: 503, contentType: 'application/problem+json',
        body: JSON.stringify({ code: 'SERVICE_UNAVAILABLE', detail: 'must-not-be-shown-brick-secret' }),
      }));
      await ownerPage.goto(`/#/brick/projects/${saved.projectId}/revisions/2/${currentRevisionId}?mode=live`);
      const selectedRevisionAlert = ownerPage.getByRole('alert');
      await expect(selectedRevisionAlert.getByRole('heading', { name: 'Brick revision could not be verified' })).toBeVisible();
      await expect(selectedRevisionAlert).not.toContainText('must-not-be-shown-brick-secret');
      await ownerPage.unroute(`**${currentViewPath}`);
      await ownerPage.route(`**${currentViewPath}`, async (route) => route.fulfill({ status: 200,
        contentType: 'application/json', body: JSON.stringify(verifiedCurrentRevision) }));
      const retryRevision = ownerPage.waitForResponse((response) => response.url().endsWith(currentViewPath)
        && response.request().method() === 'GET');
      await selectedRevisionAlert.getByRole('button', { name: 'Retry' }).click();
      expect((await retryRevision).status()).toBe(200);
      await expect(ownerPage.getByText('Current revision · Read-only view')).toBeVisible();
      await ownerPage.unroute(`**${currentViewPath}`);
      await ownerPage.getByRole('link', { name: 'Back to revision history' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Revision history' })).toBeVisible();
      await ownerPage.route(`**${currentViewPath}`, async (route) => route.fulfill({
        status: 401, contentType: 'application/problem+json', body: JSON.stringify({ code: 'AUTH_REQUIRED' }),
      }));
      await ownerPage.goto(`/#/brick/projects/${saved.projectId}/revisions/2/${currentRevisionId}?mode=live`);
      await expect(ownerPage.getByRole('heading', { name: 'Your session expired' })).toBeVisible();
      await ownerPage.unroute(`**${currentViewPath}`);
      await ownerPage.route(`**/api/v1/brick/saved-configurations/${saved.projectId}/revisions/99`, async (route) => route.fulfill({
        status: 404, contentType: 'application/problem+json', body: JSON.stringify({ code: 'NOT_FOUND' }),
      }));
      await ownerPage.goto(`/#/brick/projects/${saved.projectId}/revisions/99/50000000-0000-4000-8000-000000000099?mode=live`);
      await expect(ownerPage.getByRole('heading', { name: 'Brick revision unavailable' })).toBeVisible();
      await ownerPage.unroute(`**/api/v1/brick/saved-configurations/${saved.projectId}/revisions/99`);
      await ownerPage.goto(`/#/brick/projects/${saved.projectId}/revisions?mode=live`);
      const historyAxe = await new AxeBuilder({ page: ownerPage })
        .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
      expect(historyAxe.violations.map(({ id, impact }) => ({ id, impact }))).toEqual([]);
      await ownerPage.getByRole('link', { name: 'Back to Brick project' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Brick study renamed' })).toBeVisible();
      await ownerPage.unroute(`**/api/v1/brick/saved-configurations/${saved.projectId}/revisions`);

      await ownerPage.route('**/api/v1/projects**', async (route) => route.fulfill({
        status: 503, contentType: 'application/problem+json',
        body: JSON.stringify({ code: 'SERVICE_UNAVAILABLE', detail: 'must-not-be-shown-secret' }),
      }));
      await ownerPage.goto('/#/projects');
      await ownerPage.getByRole('link', { name: 'View saved projects' }).click();
      const listingAlert = ownerPage.getByRole('alert');
      await expect(listingAlert.getByRole('heading', { name: 'Saved projects could not be loaded' })).toBeVisible();
      await expect(listingAlert.getByText('The request failed. Try again shortly.')).toBeVisible();
      await expect(listingAlert.getByRole('button', { name: 'Retry' })).toBeVisible();
      await expect(listingAlert).not.toContainText('must-not-be-shown-secret');
      await ownerPage.unroute('**/api/v1/projects**');
  } finally {
    await foreignContext.close();
  }

  const revisionPath = `/api/v1/brick/saved-configurations/${saved.projectId}/revisions/1`;
  const saveSection = page.getByRole('heading', { name: 'Save or reopen a Brick revision' }).locator('..');
  await page.getByLabel('Brick revision number').fill('1');
  await page.route(`**${revisionPath}`, async (route) => route.fulfill({
    status: 503, contentType: 'application/problem+json',
    body: JSON.stringify({ code: 'CATALOGUE_RELEASE_UNAVAILABLE' }),
  }));
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(saveSection.getByRole('alert')).toHaveText('This saved Brick catalogue release is unavailable or could not be verified.');
  await page.unroute(`**${revisionPath}`);
  await page.route(`**${revisionPath}`, async (route) => route.fulfill({
    status: 503, contentType: 'application/problem+json',
    body: JSON.stringify({ code: 'REVISION_INTEGRITY_FAILURE' }),
  }));
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(saveSection.getByRole('alert')).toHaveText('This saved Brick revision failed integrity verification and cannot be reopened.');
  await page.unroute(`**${revisionPath}`);

  // The workspace prevents overlaps. Send an invalid design directly to verify
  // the server independently detects collisions.
  const blocked = await page.evaluate(async () => {
    const csrf = await (await fetch('/api/v1/auth/csrf')).json() as { csrfToken: string };
    const placements = [0, 1].map(() => ({ placementId: crypto.randomUUID(), partCode: 'unit',
      color: 'red', x: 0, y: 0, z: 0, rotationCode: '0' }));
    const response = await fetch('/api/v1/brick/calculations', { method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf.csrfToken },
      body: JSON.stringify({ configuration: { studio: 'BRICK', catalogueVersion: 1, placements, inventory: [] } }) });
    return { status: response.status, body: await response.json() };
  });
  expect(blocked.status).toBe(200);
  expect(blocked.body.status).toBe('BLOCKED');
  expect(blocked.body.findings.some((finding: { code: string }) => finding.code === 'COLLISION')).toBe(true);

  const axe = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
  expect(axe.violations.map(({ id, impact }) => ({ id, impact }))).toEqual([]);

  try {
    const ownerPage = listingOwnerPage!;
    const csrf = await ownerPage.evaluate(async () => (await (await fetch('/api/v1/auth/csrf', { credentials: 'same-origin' })).json() as { csrfToken: string }).csrfToken);
    const logoutResponse = await ownerPage.evaluate(async (token) => fetch('/api/v1/auth/logout', {
      method: 'POST', credentials: 'same-origin', headers: { 'X-CSRF-TOKEN': token },
    }).then((response) => response.status), csrf);
    expect(logoutResponse).toBe(204);
    await ownerPage.goto('/#/projects');
    await ownerPage.getByRole('link', { name: 'View saved projects' }).click();
    await expect(ownerPage.getByRole('alert').getByRole('heading', { name: 'Your session expired' })).toBeVisible();
    await expect(ownerPage.getByRole('link', { name: 'Sign in again' })).toHaveAttribute('href', '#/auth');
  } finally {
    await listingOwnerContext?.close();
  }

});

test('owner-scoped project rename is live-mode gated, validates input, handles stale versions and reads back persisted metadata', async ({ page, request }) => {
  test.setTimeout(90_000);
  const email = `wp11-rename-${crypto.randomUUID()}@example.invalid`;
  const password = 'Makerverse-Rename-E2E-20261215!';
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();

  await page.goto('/#/projects?mode=live');
  const shell = page.getByRole('form', { name: 'Create project shell' });
  await shell.getByLabel('Project name', { exact: true }).fill('Rename target');
  await shell.getByLabel('Studio').selectOption('BOOK');
  const createResponse = page.waitForResponse((response) => response.url().endsWith('/api/v1/project-shells')
    && response.request().method() === 'POST');
  await shell.getByRole('button', { name: 'Create project shell' }).click();
  const created = await createResponse;
  expect(created.status()).toBe(201);
  const projectId = (await created.json() as { id: string }).id;
  await expect(page.getByRole('link', { name: 'Rename target' })).toBeVisible();

  // The disposable bundle is enabled, but the route requires the explicit live-mode flag.
  await page.goto(`/#/projects/${projectId}`);
  await expect(page.getByRole('button', { name: 'Rename project' })).toHaveCount(0);
  await page.goto(`/#/projects/${projectId}?mode=live`);
  await expect(page.getByRole('heading', { name: 'Rename target' })).toBeVisible();
  const renameButton = page.getByRole('button', { name: 'Rename project' });
  await renameButton.focus();
  await page.keyboard.press('Enter');
  await expect(page.getByLabel('Project name')).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(page.getByRole('button', { name: 'Save name' })).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(page.getByRole('button', { name: 'Cancel' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(renameButton).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByLabel('Project name')).toBeFocused();
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.getByLabel('Project name')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Save name' })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  await captureVisual(page, 'project-rename-mobile');
  await page.setViewportSize({ width: 1440, height: 960 });
  await page.getByLabel('Project name').fill('   ');
  await expect(page.getByRole('button', { name: 'Save name' })).toBeDisabled();
  await page.getByLabel('Project name').fill('Renamed shell');
  const renameResponse = page.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${projectId}`)
    && response.request().method() === 'PATCH');
  await page.getByRole('button', { name: 'Save name' }).click();
  expect((await renameResponse).status()).toBe(200);
  await expect(page.getByRole('status')).toContainText('Project name updated. No design revision was created.');
  await expect(renameButton).toBeFocused();

  await page.getByRole('button', { name: 'Rename project' }).click();
  await page.getByLabel('Project name').fill('Stale rename attempt');
  await page.route(`**/api/v1/projects/${projectId}`, async (route) => route.fulfill({
    status: 409, contentType: 'application/problem+json',
    body: JSON.stringify({ code: 'METADATA_VERSION_CONFLICT', detail: 'internal-version-data' }),
  }));
  const conflictResponse = page.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${projectId}`)
    && response.request().method() === 'PATCH');
  await page.getByRole('button', { name: 'Save name' }).click();
  expect((await conflictResponse).status()).toBe(409);
  const conflictAlert = page.getByRole('alert');
  await expect(conflictAlert).toContainText('This project changed since it was loaded. Reload its details before retrying.');
  await expect(conflictAlert).not.toContainText('internal-version-data');
  await captureVisual(page, 'project-rename-conflict');
  await page.unroute(`**/api/v1/projects/${projectId}`);
  const refreshed = page.waitForResponse((response) => response.url().endsWith(`/api/v1/projects/${projectId}`)
    && response.request().method() === 'GET');
  await page.getByRole('button', { name: 'Reload project' }).click();
  expect((await refreshed).status()).toBe(200);
  await expect(page.getByRole('heading', { name: 'Renamed shell' })).toBeVisible();
  await page.getByRole('link', { name: 'Back to saved projects' }).click();
  await expect(page.getByRole('list', { name: 'Saved projects' }).getByText('Renamed shell')).toBeVisible();
  await expect(page.getByRole('list', { name: 'Saved projects' }).getByText('Project shell · not started')).toBeVisible();
});
