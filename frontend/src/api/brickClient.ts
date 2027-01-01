import { AuthApiError, authClient } from './authClient';

export type BrickPlacementInput = {
  placementId: string; partCode: string; color: string; x: number; y: number; z: number; rotationCode: string;
};
export type BrickPart = {
  partCode: string; sizeX: number; sizeY: number; sizeZ: number; colors: string[];
  rotations: number[]; connectionClass: string; description: string;
};
export type BrickCatalogue = { releaseId: string; version: number; parts: BrickPart[] };
export function getBrickCatalogue() {
  return authClient.getAuthenticatedJson<BrickCatalogue>('/api/v1/brick/catalogue/workbench');
}
export function getClassicBrickCatalogue() {
  return authClient.getAuthenticatedJson<BrickCatalogue>('/api/v1/brick/catalogue');
}
export type BrickInventoryInput = { partCode: string; color: string; availableQuantity: number };
export type BrickConfigurationInput = {
  studio: 'BRICK'; catalogueVersion: number; placements: BrickPlacementInput[]; inventory: BrickInventoryInput[];
};
export type BrickCalculationInput = { configuration: BrickConfigurationInput };
export type BrickSavedConfiguration = {
  projectId: string; name: string; currentVersion: number; revisionVersion: number; revisionId: string;
  createdAt: string; current: boolean; catalogueDigest: string;
  configuration: {
    studio: 'BRICK'; catalogueVersion: 1; catalogueRelease: string; gridUnit: null;
    placements: BrickPlacementInput[];
    inventory: Array<Omit<BrickInventoryInput, 'availableQuantity'> & { availableQuantity: number | null }>;
  };
  calculation: BrickCalculation;
};
export type BrickRevisionHistoryItem = {
  revisionId: string; version: number; createdAt: string; catalogueReleaseId: string;
  catalogueVersion: number; catalogueDigest: string; current: boolean;
};
export type BrickRevisionHistory = { projectId: string; currentVersion: number; revisions: BrickRevisionHistoryItem[] };
export type BrickCalculation = {
  catalogueRelease: string; status: 'READY' | 'BLOCKED'; connected: boolean;
  bounds: Array<{ placementId: string; bounds: { minX: number; minY: number; minZ: number; maxX: number; maxY: number; maxZ: number } }>;
  inventory: Array<{ partCode: string; color: string; requiredQuantity: number; availableQuantity: number | null;
    missingQuantity: number | null; state: 'UNKNOWN' | 'SUFFICIENT' | 'SHORTAGE' }>;
  stages: Array<{ number: number; placementIds: string[] }>;
  findings: Array<{ code: string; targetIds: string[] }>;
  instructions: { catalogueReleaseId: string; steps: Array<{ sequence: number; stage: number; placementId: string;
    partCode: string; color: string; x: number; y: number; z: number; rotationDegrees: number }> };
};

export function calculateBrick(input: BrickCalculationInput) {
  return authClient.postAuthenticatedJson<BrickCalculation>('/api/v1/brick/calculations', input);
}

export function exportBrick(input: BrickCalculationInput, format: 'csv' | 'pdf') {
  return authClient.postAuthenticatedFile(`/api/v1/brick/calculations/${format}`, input);
}

export function exportSavedBrickRevision(projectId: string, revisionId: string, format: 'csv' | 'pdf') {
  return authClient.postAuthenticatedFile(`/api/v1/projects/${encodeURIComponent(projectId)}/exports`, {
    revisionId, format: format.toUpperCase(),
  });
}

export function createSavedBrickConfiguration(input: BrickCalculationInput, operationId: string, deadline: string) {
  return authClient.postAuthenticatedJson<BrickSavedConfiguration>('/api/v1/brick/saved-configurations', { operationId, ...input }, deadline);
}

export function saveBrickRevision(projectId: string, expectedVersion: number, input: BrickCalculationInput, requestId: string, deadline: string) {
  return authClient.postAuthenticatedJson<BrickSavedConfiguration>(
    `/api/v1/brick/saved-configurations/${encodeURIComponent(projectId)}/revisions`, { requestId, expectedVersion, ...input }, deadline,
  );
}

export async function reopenBrickRevision(projectId: string, version: number, expectedRevisionId?: string,
                                           signal?: AbortSignal): Promise<BrickSavedConfiguration> {
  const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
  if (!uuid.test(projectId) || !Number.isSafeInteger(version) || version < 1
    || (expectedRevisionId !== undefined && !uuid.test(expectedRevisionId))) {
    throw new AuthApiError(400, 'The selected Brick revision is invalid.');
  }
  const value = await authClient.getAuthenticatedJson<unknown>(
    `/api/v1/brick/saved-configurations/${encodeURIComponent(projectId)}/revisions/${version}`, signal,
  );
  if (!isRecord(value) || value.projectId !== projectId || !Number.isSafeInteger(value.currentVersion)
    || Number(value.currentVersion) < version || value.revisionVersion !== version
    || typeof value.revisionId !== 'string' || !uuid.test(value.revisionId)
    || typeof value.createdAt !== 'string' || Number.isNaN(Date.parse(value.createdAt))
    || typeof value.current !== 'boolean' || value.current !== (value.revisionVersion === value.currentVersion)
    || typeof value.catalogueDigest !== 'string' || !/^[0-9a-f]{64}$/.test(value.catalogueDigest)
    || (expectedRevisionId !== undefined && value.revisionId !== expectedRevisionId)
    || !isRecord(value.configuration) || value.configuration.studio !== 'BRICK'
    || !Number.isSafeInteger(value.configuration.catalogueVersion)
    || typeof value.configuration.catalogueRelease !== 'string'
    || !isRecord(value.calculation) || value.calculation.catalogueRelease !== value.configuration.catalogueRelease) {
    throw new AuthApiError(502, 'The selected Brick revision could not be verified.');
  }
  return value as unknown as BrickSavedConfiguration;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function hasKeys(value: Record<string, unknown>, expected: readonly string[]) {
  return Object.keys(value).length === expected.length && expected.every((key) => Object.hasOwn(value, key));
}

export async function getBrickRevisionHistory(projectId: string, signal?: AbortSignal): Promise<BrickRevisionHistory> {
  const value = await authClient.getAuthenticatedJson<unknown>(
    `/api/v1/brick/saved-configurations/${encodeURIComponent(projectId)}/revisions`, signal,
  );
  if (!isRecord(value) || !hasKeys(value, ['projectId', 'currentVersion', 'revisions'])
    || value.projectId !== projectId || !Number.isSafeInteger(value.currentVersion) || Number(value.currentVersion) < 1
    || !Array.isArray(value.revisions) || value.revisions.length === 0) {
    throw new AuthApiError(502, 'Brick revision history could not be loaded.');
  }
  const revisions = value.revisions.map((entry): BrickRevisionHistoryItem => {
    if (!isRecord(entry) || !hasKeys(entry, ['revisionId', 'version', 'createdAt', 'catalogueReleaseId',
      'catalogueVersion', 'catalogueDigest', 'current'])
      || typeof entry.revisionId !== 'string'
      || !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(entry.revisionId)
      || !Number.isSafeInteger(entry.version) || Number(entry.version) < 1
      || typeof entry.createdAt !== 'string' || Number.isNaN(Date.parse(entry.createdAt))
      || typeof entry.catalogueReleaseId !== 'string' || !/^[A-Z0-9-]{1,80}$/.test(entry.catalogueReleaseId)
      || !Number.isSafeInteger(entry.catalogueVersion) || Number(entry.catalogueVersion) < 1
      || typeof entry.catalogueDigest !== 'string' || !/^[0-9a-f]{64}$/.test(entry.catalogueDigest)
      || typeof entry.current !== 'boolean') {
      throw new AuthApiError(502, 'Brick revision history could not be loaded.');
    }
    return {
      revisionId: entry.revisionId, version: Number(entry.version), createdAt: entry.createdAt,
      catalogueReleaseId: entry.catalogueReleaseId, catalogueVersion: Number(entry.catalogueVersion),
      catalogueDigest: entry.catalogueDigest, current: entry.current,
    };
  });
  if (revisions.some((revision, index) => (index > 0 && revisions[index - 1].version <= revision.version)
      || revision.current !== (revision.version === Number(value.currentVersion)))
    || revisions.filter((revision) => revision.current).length !== 1
    || new Set(revisions.map((revision) => revision.revisionId)).size !== revisions.length) {
    throw new AuthApiError(502, 'Brick revision history could not be loaded.');
  }
  return { projectId, currentVersion: Number(value.currentVersion), revisions };
}
