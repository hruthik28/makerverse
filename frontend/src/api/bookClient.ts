import { authClient } from './authClient';

export type BookCalculationInput = {
  bindingType: string;
  printedPageCount: number;
  signatureCapacity: number;
  trimWidthMm: string;
  trimHeightMm: string;
  sheetWidthMm: string;
  sheetHeightMm: string;
  margins: { topMm: string; rightMm: string; bottomMm: string; leftMm: string };
  stockThicknessMm?: string;
  pageOrder?: number[];
};

export type BookCalculation = {
  design: {
    imposition: { bindingType: 'SADDLE_STITCH' | 'PAMPHLET_STITCH'; signatures: Array<{ index: number; sheets: Array<{
      index: number; widthMm: number; heightMm: number; sides: Array<{ name: 'FRONT' | 'BACK'; slots: Array<{ slotId: string; pageNumber: number | null; xMm: number; yMm: number; widthMm: number; heightMm: number }> }>;
    }> }> };
    summary: { printedPageCount: number; blankPageCount: number; physicalSheetCount: number;
      physicalLeafCount: number; signatureCount: number; signatures: Array<{ index: number; printedPageCount: number;
        blankPageCount: number; physicalSheetCount: number; physicalLeafCount: number }> };
    marks: Array<{ id: string; kind: 'STAPLE' | 'SEWING_HOLE'; signatureIndex: number; sheetIndex: number; side: 'FRONT' | 'BACK'; xMm: number; yBaseMm: number; yOffsetNumerator: number; yOffsetDenominator: number; trimHeightMm: number }>;
    materials: { basis: string; bodySheets: number; bodyPaperMassGrams: number; spineWidthMm: number;
      coverWidthMm: number; coverHeightMm: number; coverMassGrams: number; stapleCount: number; threadLengthMm: number };
    instructions: Array<{ index: number; text: string; targetIds: string[] }>;
    tools: Array<{ name: string; quantity: number }>;
  };
  sheetFit: { status: 'FITS' | 'DOES_NOT_FIT'; outOfBoundsSlotIds: string[] };
};

export function calculateBook(input: BookCalculationInput) {
  return authClient.postAuthenticatedJson<BookCalculation>('/api/v1/book/calculations', input);
}

export type SavedBook = {
  projectId: string; name: string; currentVersion: number; revisionVersion: number; revisionId: string;
  createdAt: string; current: boolean; configuration: BookCalculationInput; calculation: BookCalculation;
};

export function createSavedBook(configuration: BookCalculationInput, operationId: string, deadline: string) {
  return authClient.postAuthenticatedJson<SavedBook>('/api/v1/book/saved-configurations', { operationId, configuration }, deadline);
}

export function saveBookRevision(projectId: string, expectedVersion: number, configuration: BookCalculationInput, requestId: string, deadline: string) {
  return authClient.postAuthenticatedJson<SavedBook>(`/api/v1/book/saved-configurations/${encodeURIComponent(projectId)}/revisions`, { requestId, expectedVersion, configuration }, deadline);
}

export async function reopenBook(projectId: string, version: number): Promise<SavedBook> {
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(projectId) || !Number.isSafeInteger(version) || version < 1) {
    return Promise.reject(new Error('Enter a valid project ID and revision number.'));
  }
  const value = await authClient.getAuthenticatedJson<SavedBook>(`/api/v1/book/saved-configurations/${encodeURIComponent(projectId)}/revisions/${version}`);
  if (!value || value.projectId !== projectId || value.revisionVersion !== version
    || !Number.isSafeInteger(value.currentVersion) || value.currentVersion < version
    || value.current !== (value.currentVersion === version)
    || typeof value.revisionId !== 'string' || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(value.revisionId)) {
    throw new Error('The selected Book revision could not be verified.');
  }
  return value;
}

export type BookRevisionHistory = {
  projectId: string; currentVersion: number;
  revisions: Array<{ revisionId: string; version: number; createdAt: string; current: boolean }>;
};

export async function getBookRevisionHistory(projectId: string): Promise<BookRevisionHistory> {
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(projectId))
    throw new Error('Enter a valid Book project ID.');
  const history = await authClient.getAuthenticatedJson<BookRevisionHistory>(
    `/api/v1/book/saved-configurations/${encodeURIComponent(projectId)}/revisions`);
  if (!history || history.projectId !== projectId || !Number.isSafeInteger(history.currentVersion)
    || !Array.isArray(history.revisions) || !history.revisions.length || history.revisions.length > 100
    || history.revisions.some((r, i, all) => !Number.isSafeInteger(r.version) || r.version < 1
      || (i > 0 && all[i - 1].version <= r.version) || r.current !== (r.version === history.currentVersion))
    || history.revisions.filter(r => r.current).length !== 1)
    throw new Error('Book revision history could not be verified.');
  return history;
}

export type BookExportFormat = 'PDF' | 'SVG' | 'CSV';

export function exportBook(saved: SavedBook, format: BookExportFormat) {
  return authClient.postAuthenticatedFile(`/api/v1/projects/${encodeURIComponent(saved.projectId)}/exports`, { revisionId: saved.revisionId, format });
}
