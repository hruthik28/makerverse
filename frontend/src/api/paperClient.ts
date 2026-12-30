import { authClient } from './authClient';

export type PaperFamily = 'CUBE' | 'CUBOID' | 'TRIANGULAR_PRISM' | 'SQUARE_PYRAMID';
export type PaperConfig = { studio: 'PAPER'; modelFamily: PaperFamily; dimensions: { unit: 'mm'; parameters: Record<string, string> } };
type Point = { x: number; y: number };
type Bounds = { minX: number; minY: number; maxX: number; maxY: number };
export type PaperDesign = {
  solid: { vertices: Array<Point & { id: string; z: number }>; faces: Array<{ id: string; vertexIds: string[] }> };
  net: { faces: Array<{ id: string; points: Point[] }>; tabs: Array<{ points: Point[] }>; folds: Array<{ faceA: string; faceB: string; edgeA: string; edgeB: string }>; cutBounds: Bounds };
  markings: { cutLines: Array<{ id: string; start: Point; end: Point }>; foldLines: Array<{ id: string; start: Point; end: Point }> };
  instructions: Array<{ index: number; text: string; targetIds: string[] }>;
};
export type PaperProject = { projectId: string; name: string; version: number; configuration: Partial<PaperConfig> };
const deadline = () => new Date(Date.now() + 120000).toISOString().replace(/\.(\d{3})Z$/, '.$1000Z');
export const derivePaper = (config: PaperConfig) => authClient.postAuthenticatedJson<PaperDesign>('/api/v1/paper/workspace/derive', config);
export const paperAvailable = () => authClient.getAuthenticatedJson<{ available: boolean }>('/api/v1/paper/workspace');
export const openPaper = (id: string) => authClient.getAuthenticatedJson<PaperProject>('/api/v1/paper/workspace/projects/' + encodeURIComponent(id));
export async function createPaper(name: string) {
  const response = await authClient.postAuthenticatedJson<{ project: { projectId: string; name: string; currentVersion: number } }>(
    '/api/v1/projects', { operationId: crypto.randomUUID(), name, studio: 'PAPER' }, deadline());
  return { projectId: response.project.projectId, name: response.project.name, version: response.project.currentVersion };
}
export async function savePaper(projectId: string, version: number, configuration: PaperConfig) {
  const response = await authClient.putAuthenticatedJson<{ project: { projectId: string; name: string; currentVersion: number } }>(
    '/api/v1/projects/' + encodeURIComponent(projectId) + '/configuration',
    { requestId: crypto.randomUUID(), expectedVersion: version, studioSchemaVersion: 1,
      derivationVersion: 'PAPER-GEOMETRY-NET-1', template: null, configuration }, deadline());
  return { projectId: response.project.projectId, name: response.project.name, version: response.project.currentVersion };
}

export type PaperAssessment = { layout: { status: 'FITS' | 'DOES_NOT_FIT' | 'INVALID'; findings: Array<{ code: string; message: string }> };
  estimate: { occupiedAreaMm2: number; utilizationPercent: number; warnings: string[] } | null };
export const assessPaper = (config: PaperConfig) => authClient.postAuthenticatedJson<PaperAssessment>('/api/v1/paper/workspace/assess', config);
export const exportPaper = (id: string, version: number, format: 'pdf'|'svg') =>
  authClient.postAuthenticatedFile('/api/v1/paper/workspace/projects/' + encodeURIComponent(id) + '/export/' + format, { version });

export type PaperCanvasV2 = {
  studio: 'PAPER';
  sheet: { widthUm: number; heightUm: number; topUm: number; rightUm: number; bottomUm: number; leftUm: number };
  objects: Array<{ id: string; modelFamily: PaperFamily; dimensions: PaperConfig['dimensions'];
    centerXUm: number; centerYUm: number; quarterTurns: number; foldStage: number; foldDirection: 'MOUNTAIN'|'VALLEY' }>;
};
export type PaperCanvasRevision = { projectId: string; revisionId: string; version: number; createdAt: string;
  configuration: PaperCanvasV2; canonicalSnapshot: string; fingerprint: string; replayed: boolean };
const canvasEnvelope = (version: number, configuration: PaperCanvasV2) => ({ requestId: crypto.randomUUID(),
  expectedVersion: version, studioSchemaVersion: 2, derivationVersion: 'PAPER-CANVAS-2', configuration });
export const savePaperCanvasV2 = (id: string, version: number, configuration: PaperCanvasV2) =>
  authClient.postAuthenticatedJson<PaperCanvasRevision>('/api/v1/paper/workspace/projects/' + encodeURIComponent(id) + '/canvas-v2/revisions',
    canvasEnvelope(version, configuration), deadline());
export const paperCanvasHistory = (id: string) =>
  authClient.getAuthenticatedJson<PaperCanvasRevision[]>('/api/v1/paper/workspace/projects/' + encodeURIComponent(id) + '/canvas-v2/revisions');
export const openPaperCanvasRevision = (id: string, version: number) =>
  authClient.getAuthenticatedJson<PaperCanvasRevision>('/api/v1/paper/workspace/projects/' + encodeURIComponent(id) + '/canvas-v2/revisions/' + version);
export const exportPaperCanvasRevision = (id: string, version: number, format: 'pdf'|'svg') =>
  authClient.postAuthenticatedFile('/api/v1/paper/workspace/projects/' + encodeURIComponent(id) + '/canvas-v2/revisions/' + version + '/export/' + format, {});
