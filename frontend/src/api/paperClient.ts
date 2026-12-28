import { authClient } from './authClient';

export type PaperFamily = 'CUBE' | 'CUBOID' | 'TRIANGULAR_PRISM' | 'SQUARE_PYRAMID';
export type PaperConfiguration = {
  studio: 'PAPER';
  modelFamily: PaperFamily;
  dimensions: { unit: 'mm'; parameters: Record<string, string> };
  sheet: { source: 'CUSTOM'; unit: 'mm'; width: string; height: string; orientation: 'PORTRAIT' | 'LANDSCAPE';
    margins: { unit: 'mm'; top: string; right: string; bottom: string; left: string } };
  stock: { source: 'CUSTOM'; category: 'PAPER' | 'CARD'; gsm: string; thickness: { value: string; unit: 'mm' } };
  copies: number;
};
export type PaperCalculation = {
  assessment: {
    design: { net: { faces: Array<{ id: string; points: Array<{ x: number; y: number }> }>;
      folds: unknown[]; tabs: Array<{ points: Array<{ x: number; y: number }> }> };
      markings: { cutLines: Array<{ id: string; start: { x: number; y: number }; end: { x: number; y: number } }>;
        foldLines: Array<{ id: string; start: { x: number; y: number }; end: { x: number; y: number } }> };
      instructions: Array<{ index: number; text: string; targetIds: string[] }> };
    layout: { status: 'FITS' | 'DOES_NOT_FIT' | 'INVALID'; findings: Array<{ code: string; message: string }> };
  };
  estimate: { sheets: number; copies: number; utilizationPercent: number; warnings: string[] } | null;
  copies: number;
};
export type SavedPaper = { projectId: string; revisionId: string; version: number; name: string; configuration: PaperConfiguration };
type PaperSaveResponse = { revision: { revisionId: string; version: number; configuration: PaperConfiguration };
  project: { projectId: string; name: string } };

export function calculatePaper(input: PaperConfiguration) {
  return authClient.postAuthenticatedJson<PaperCalculation>('/api/v1/paper/calculations', input);
}
export function reopenPaper(projectId: string) {
  return authClient.getAuthenticatedJson<SavedPaper>(`/api/v1/paper/projects/${encodeURIComponent(projectId)}`);
}
export function createPaper(name: string, operationId: string, deadline: string) {
  return authClient.postAuthenticatedJson<{ project: { projectId: string; currentVersion: number; name: string };
    revision: { revisionId: string } } | { projectId: string; operationId: string; status: string }>(
    '/api/v1/projects', { operationId, name, studio: 'PAPER' }, deadline);
}
export function savePaper(projectId: string, version: number, configuration: PaperConfiguration, requestId: string, deadline: string) {
  return authClient.postAuthenticatedJson<PaperSaveResponse>(`/api/v1/paper/projects/${encodeURIComponent(projectId)}/configuration`,
    { requestId, expectedVersion: version, studioSchemaVersion: 1, derivationVersion: 'PAPER-GEOMETRY-NET-1', configuration, template: null }, deadline);
}
export function exportPaper(saved: SavedPaper, format: 'PDF' | 'SVG') {
  return authClient.postAuthenticatedFile(`/api/v1/paper/projects/${encodeURIComponent(saved.projectId)}/exports`,
    { revisionId: saved.revisionId, format });
}
