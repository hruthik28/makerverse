import { AuthApiError, authClient } from './authClient';

export type ProjectStudio = 'PAPER' | 'BOOK' | 'BRICK';
export type ProjectSort = 'updatedAt' | 'createdAt' | 'name';
export type PendingProjectCreate = { name: string; studio: ProjectStudio; operationId: string };

export function projectCreateOperation(previous: PendingProjectCreate | null, name: string, studio: ProjectStudio,
  newId: () => string = () => crypto.randomUUID()): PendingProjectCreate {
  return previous?.name === name && previous.studio === studio ? previous : { name, studio, operationId: newId() };
}
export type ProjectSummary = {
  id: string;
  studio: ProjectStudio;
  name: string;
  createdAt: string;
  updatedAt: string;
  currentVersion: number;
  currentRevisionId: string | null;
};
export type ProjectPage = { items: ProjectSummary[]; nextCursor: string | null };
export type ProjectDetail = {
  id: string;
  studio: ProjectStudio;
  name: string;
  createdAt: string;
  updatedAt: string;
  lifecycleState: 'NOT_STARTED' | 'HAS_SAVED_REVISION';
  metadataVersion: number;
};
export type ProjectRename = { projectId: string; name: string; metadataVersion: number; currentVersion: number; updatedAt: string };
export type ProjectPageRequest = {
  query: string;
  studio: ProjectStudio | null;
  sort: ProjectSort;
  direction: 'asc' | 'desc';
  limit: number;
  cursor: string | null;
};

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function parsePage(value: unknown): ProjectPage {
  if (!isRecord(value) || !Array.isArray(value.items)
    || !(value.nextCursor === null || (typeof value.nextCursor === 'string' && value.nextCursor.length > 0))) {
    throw new AuthApiError(200, 'The application returned an unexpected project list.');
  }
  const items = value.items.map((item): ProjectSummary => {
    if (!isRecord(item) || typeof item.id !== 'string'
      || !['PAPER', 'BOOK', 'BRICK'].includes(String(item.studio))
      || typeof item.name !== 'string' || typeof item.createdAt !== 'string' || Number.isNaN(Date.parse(item.createdAt))
      || typeof item.updatedAt !== 'string' || Number.isNaN(Date.parse(item.updatedAt))
      || typeof item.currentVersion !== 'number' || !Number.isSafeInteger(item.currentVersion) || item.currentVersion < 0
      || !(item.currentRevisionId === null || typeof item.currentRevisionId === 'string')
      || (item.currentVersion === 0) !== (item.currentRevisionId === null)) {
      throw new AuthApiError(200, 'The application returned an unexpected project list.');
    }
    return {
      id: item.id, studio: item.studio as ProjectStudio, name: item.name,
      createdAt: item.createdAt, updatedAt: item.updatedAt, currentVersion: item.currentVersion,
      currentRevisionId: item.currentRevisionId as string | null,
    };
  });
  return { items, nextCursor: value.nextCursor as string | null };
}

export async function listProjects(request: ProjectPageRequest, signal?: AbortSignal): Promise<ProjectPage> {
  if (!Number.isInteger(request.limit) || request.limit < 1 || request.limit > 100) {
    throw new AuthApiError(0, 'The project list request could not be completed.');
  }
  const params = new URLSearchParams({ sort: request.sort, direction: request.direction, limit: String(request.limit) });
  if (request.query) params.set('query', request.query);
  if (request.studio) params.set('studio', request.studio);
  if (request.cursor) params.set('cursor', request.cursor);
  const result = await authClient.getAuthenticatedJson<unknown>(`/api/v1/projects?${params.toString()}`, signal);
  return parsePage(result);
}

export async function getProjectDetail(projectId: string, signal?: AbortSignal): Promise<ProjectDetail> {
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(projectId)) {
    throw new AuthApiError(0, 'The project could not be loaded.');
  }
  const value: unknown = await authClient.getAuthenticatedJson<unknown>(`/api/v1/projects/${projectId}`, signal);
  const expectedKeys = ['createdAt', 'id', 'lifecycleState', 'metadataVersion', 'name', 'studio', 'updatedAt'];
  if (!isRecord(value) || Object.keys(value).sort().join('|') !== expectedKeys.join('|')
    || value.id !== projectId || typeof value.name !== 'string'
    || typeof value.studio !== 'string' || !['PAPER', 'BOOK', 'BRICK'].includes(value.studio)
    || typeof value.createdAt !== 'string' || Number.isNaN(Date.parse(value.createdAt))
    || typeof value.updatedAt !== 'string' || Number.isNaN(Date.parse(value.updatedAt))
    || typeof value.metadataVersion !== 'number' || !Number.isSafeInteger(value.metadataVersion) || value.metadataVersion < 1
    || (value.lifecycleState !== 'NOT_STARTED' && value.lifecycleState !== 'HAS_SAVED_REVISION')) {
    throw new AuthApiError(200, 'The application returned an unexpected project detail.');
  }
  return {
    id: value.id,
    studio: value.studio as ProjectStudio,
    name: value.name,
    createdAt: value.createdAt,
    updatedAt: value.updatedAt,
    lifecycleState: value.lifecycleState,
    metadataVersion: value.metadataVersion,
  };
}

export async function renameProject(projectId: string, expectedMetadataVersion: number, name: string): Promise<ProjectRename> {
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(projectId)
    || !Number.isSafeInteger(expectedMetadataVersion) || expectedMetadataVersion < 1
    || typeof name !== 'string' || name.trim().length === 0 || [...name.trim()].length > 120) {
    throw new AuthApiError(400, 'Check the project name and try again.', { '/name': 'Enter a valid project name.' });
  }
  const value: unknown = await authClient.patchAuthenticatedJson<unknown>(`/api/v1/projects/${projectId}`,
    { expectedMetadataVersion, name });
  const expectedKeys = ['currentVersion', 'metadataVersion', 'name', 'projectId', 'updatedAt'];
  if (!isRecord(value) || Object.keys(value).sort().join('|') !== expectedKeys.join('|')
    || value.projectId !== projectId || typeof value.name !== 'string'
    || typeof value.metadataVersion !== 'number' || !Number.isSafeInteger(value.metadataVersion)
    || value.metadataVersion !== expectedMetadataVersion + 1
    || typeof value.currentVersion !== 'number' || !Number.isSafeInteger(value.currentVersion) || value.currentVersion < 0
    || typeof value.updatedAt !== 'string' || Number.isNaN(Date.parse(value.updatedAt))) {
    throw new AuthApiError(200, 'The application returned an unexpected rename response.');
  }
  return value as ProjectRename;
}

export async function createProjectShell(name: string, studio: ProjectStudio, operationId: string) {
  const result = await authClient.postAuthenticatedJson<unknown>('/api/v1/project-shells', { operationId, name, studio });
  if (!isRecord(result) || typeof result.id !== 'string' || result.studio !== studio
    || typeof result.name !== 'string' || typeof result.createdAt !== 'string'
    || typeof result.updatedAt !== 'string' || result.currentVersion !== 0
    || result.currentRevisionId !== null || typeof result.replayed !== 'boolean') {
    throw new AuthApiError(200, 'The application returned an unexpected project response.');
  }
  return result;
}
