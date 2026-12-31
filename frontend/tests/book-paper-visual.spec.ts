import { expect, test } from '@playwright/test';

test('Paper previews expose validated nets, folds and local downloads', async ({ page }, info) => {
  await page.route('**/api/v1/auth/session', route => route.fulfill({ status: 401 }));
  await page.goto('/#/paper-workspace');
  await expect(page.getByRole('heading', { name: 'Explore paper models' })).toBeVisible();
  for (const model of ['Cube', 'Cuboid', 'Triangular prism', 'Square pyramid']) {
    await page.getByRole('button', { name: model, exact: true }).click();
    await expect(page.getByRole('img', { name: model + ' validated net' })).toBeVisible();
    const download = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Download preview SVG' }).click();
    expect((await download).suggestedFilename()).toContain('paper-preview-');
    await page.getByRole('button', { name: 'Fold sequence' }).click();
    await expect(page.getByRole('img', { name: 'Interactive folded net' })).toBeVisible();
    await page.getByRole('button', { name: 'Next stage' }).click();
    await page.getByRole('button', { name: 'Printable net' }).click();
  }
  await page.getByRole('button', { name: '3D model' }).click();
  await expect(page.getByRole('img', { name: 'Rotatable folded solid' })).toBeVisible();
  await page.screenshot({ path: info.outputPath('paper-preview.png'), fullPage: true });
});

test('Book shows calculated sheets and binding-specific guides, and adds pages', async ({ page }, info) => {
  await page.route('**/api/v1/auth/session', route => route.fulfill({
    json: { id: '11111111-1111-4111-8111-111111111111', email: 'book@example.invalid' },
  }));
  await page.route('**/api/v1/auth/csrf', route => route.fulfill({ json: { csrfToken: 'a'.repeat(43) } }));
  await page.route('**/api/v1/book/calculations', async route => {
    const input = route.request().postDataJSON() as { bindingType: string; printedPageCount: number; signatureCapacity: number; pageOrder?: number[] };
    const saddle = input.bindingType === 'SADDLE_STITCH';
    const count = input.printedPageCount, capacity = input.signatureCapacity;
    const order = input.pageOrder ?? Array.from({ length: count }, (_, i) => i+1);
    const pageAt = (n: number) => n > count ? null : order[n-1];
    const signatures = Array.from({ length: Math.ceil(count/capacity) }, (_, si) => ({
      index: si+1, sheets: Array.from({ length: capacity/4 }, (_, sh) => {
        const left=si*capacity+1+2*sh, right=(si+1)*capacity-2*sh;
        const slot=(id: string, n: number, x: number) => ({ slotId: si+'-'+sh+id, pageNumber: pageAt(n), xMm:x, yMm:10, widthMm:148, heightMm:210 });
        return { index: sh+1, widthMm:320, heightMm:230, sides: [
          { name:'FRONT', slots:[slot('fl',right,12),slot('fr',left,160)] },
          { name:'BACK', slots:[slot('bl',left+1,12),slot('br',right-1,160)] },
        ] };
      }),
    }));
    const marks = signatures.flatMap(sig => (saddle ? [1,2] : [1,2,3]).map((n, i) => ({
      id: sig.index+'-'+n, kind: saddle ? 'STAPLE' : 'SEWING_HOLE', signatureIndex:sig.index, sheetIndex:1,
      side:'FRONT', xMm:160, yBaseMm:10, trimHeightMm:210, yOffsetNumerator:n, yOffsetDenominator:saddle?3:4,
    })));
    await route.fulfill({ json: { design: { imposition:{ bindingType:input.bindingType, signatures }, marks,
      summary:{ printedPageCount:count, blankPageCount:0, physicalSheetCount:count/4, physicalLeafCount:count/2,
        signatureCount:signatures.length, signatures:signatures.map(s=>({ index:s.index, printedPageCount:capacity,
          blankPageCount:0, physicalSheetCount:capacity/4, physicalLeafCount:capacity/2 })) },
      materials:{ basis:'Preview', bodySheets:count/4, bodyPaperMassGrams:10, spineWidthMm:1, coverWidthMm:300,
        coverHeightMm:210, coverMassGrams:4, stapleCount:2, threadLengthMm:0 }, instructions:[], tools:[] },
      sheetFit:{ status:'FITS', outOfBoundsSlotIds:[] } } });
  });
  await page.goto('/#/book-calculation');
  await page.getByRole('button', { name:'A5 saddle notebook' }).click();
  await expect(page.getByRole('group', { name:'Selected imposed sheet' })).toBeVisible();
  await page.getByRole('button', { name:'3. Staple' }).click();
  await expect(page.getByRole('img', { name:'Staple binding diagram' })).toBeVisible();
  await page.screenshot({ path: info.outputPath('book-binding.png'), fullPage: true });
  await page.getByRole('button', { name:'Add 4 pages' }).click();
  await expect(page.getByRole('button', { name:/Page 28 Position 28/ })).toBeVisible();
  await page.getByRole('button', { name:'A6 sewn booklet' }).click();
  await expect(page.getByRole('button', { name:'3. Sew' })).toBeVisible();
  await page.getByRole('button', { name:'3. Sew' }).click();
  await expect(page.getByRole('img', { name:'Sew binding diagram' })).toBeVisible();
});
