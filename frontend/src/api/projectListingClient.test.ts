import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthApiError } from './authClient';
import { createProjectShell, getProjectDetail, listProjects, projectCreateOperation, renameProject } from './projectListingClient';

afterEach(() => vi.unstubAllGlobals());

describe('project listing client', () => {
  it('reuses the create identity for an unchanged retry and changes it for a different request', () => {
    const newId = vi.fn().mockReturnValueOnce('first').mockReturnValueOnce('second');
    const first = projectCreateOperation(null, 'Tower', 'BRICK', newId);
    expect(projectCreateOperation(first, 'Tower', 'BRICK', newId)).toBe(first);
    expect(projectCreateOperation(first, 'Tower', 'BOOK', newId).operationId).toBe('second');
    expect(newId).toHaveBeenCalledTimes(2);
  });
  it('sends server filters and the opaque continuation cursor with same-origin credentials', async () => {
    const response = { items: [{ id: 'p-1', studio: 'BRICK', name: 'Tower', createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-02T00:00:00Z', currentVersion: 2, currentRevisionId: 'r-2' }], nextCursor: 'opaque-cursor' };
    const fetchMock = vi.fn(async () => new Response(JSON.stringify(response), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);

    const page = await listProjects({ query: 'tower', studio: 'BRICK', sort: 'name', direction: 'asc',
      limit: 20, cursor: 'opaque-cursor' });

    expect(page.items[0]).toMatchObject({ id: 'p-1', name: 'Tower', currentVersion: 2 });
    expect(page.nextCursor).toBe('opaque-cursor');
    expect(fetchMock).toHaveBeenCalledOnce();
    const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toContain('/api/v1/projects?');
    expect(url).toContain('query=tower');
    expect(url).toContain('studio=BRICK');
    expect(url).toContain('cursor=opaque-cursor');
    expect(init.credentials).toBe('same-origin');
    expect(init.cache).toBe('no-store');
  });

  it('rejects malformed list responses without rendering partial data', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ items: [{ id: 'p-1' }], nextCursor: null }), { status: 200 })));
    await expect(listProjects({ query: '', studio: null, sort: 'updatedAt', direction: 'desc', limit: 20, cursor: null }))
      .rejects.toMatchObject({ status: 200, message: 'The application returned an unexpected project list.' });
  });

  it('does not send an unsupported page size', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    await expect(listProjects({ query: '', studio: null, sort: 'updatedAt', direction: 'desc', limit: 101, cursor: null }))
      .rejects.toBeInstanceOf(AuthApiError);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('accepts a metadata-only version-zero shell in a server listing page', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
      items: [{ id: 'shell-1', studio: 'BOOK', name: 'Book notes', createdAt: '2026-12-01T00:00:00Z',
        updatedAt: '2026-12-01T00:00:00Z', currentVersion: 0, currentRevisionId: null }], nextCursor: null,
    }), { status: 200 })));
    const page = await listProjects({ query: '', studio: null, sort: 'updatedAt', direction: 'desc', limit: 20, cursor: null });
    expect(page.items[0]).toMatchObject({ currentVersion: 0, currentRevisionId: null });
  });

  it('creates an authenticated metadata shell with CSRF and no client owner field', async () => {
    const calls: Array<[string, RequestInit | undefined]> = [];
    vi.stubGlobal('fetch', vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
      const url = String(input);
      calls.push([url, init]);
      if (url === '/api/v1/auth/csrf') return new Response(JSON.stringify({ csrfToken: 'a'.repeat(43) }), { status: 200 });
      return new Response(JSON.stringify({ id: 'shell-2', studio: 'BRICK', name: 'Tower shell',
        createdAt: '2026-12-01T00:00:00Z', updatedAt: '2026-12-01T00:00:00Z', metadataVersion: 1,
        currentVersion: 0, currentRevisionId: null, replayed: false }), { status: 201 });
    }));
    const shell = await createProjectShell('Tower shell', 'BRICK', '50000000-0000-4000-8000-000000000001');
    expect(shell.currentVersion).toBe(0);
    const [url, init] = calls[1];
    expect(url).toBe('/api/v1/project-shells');
    expect(init?.credentials).toBe('same-origin');
    expect((init?.headers as Record<string, string>)['X-CSRF-TOKEN']).toBe('a'.repeat(43));
    expect(JSON.parse(String(init?.body))).toEqual({ operationId: '50000000-0000-4000-8000-000000000001',
      name: 'Tower shell', studio: 'BRICK' });
    expect(String(init?.body)).not.toContain('ownerId');
  });

  it('loads and validates only the allowlisted owner project metadata response', async () => {
    const id = '50000000-0000-4000-8000-000000000001';
    const fetchMock = vi.fn(async () => new Response(JSON.stringify({ id, studio: 'BOOK', name: 'Field notes',
      createdAt: '2026-12-01T00:00:00Z', updatedAt: '2026-12-02T00:00:00Z', lifecycleState: 'NOT_STARTED',
      metadataVersion: 1 }), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);
    const detail = await getProjectDetail(id);
    expect(detail.lifecycleState).toBe('NOT_STARTED');
    expect(fetchMock).toHaveBeenCalledOnce();
    const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toBe(`/api/v1/projects/${id}`);
    expect(init.credentials).toBe('same-origin');
    expect(init.cache).toBe('no-store');
  });

  it('rejects extra revision or internal fields in project detail responses', async () => {
    const id = '50000000-0000-4000-8000-000000000001';
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ id, studio: 'BOOK', name: 'Field notes',
      createdAt: '2026-12-01T00:00:00Z', updatedAt: '2026-12-02T00:00:00Z', lifecycleState: 'HAS_SAVED_REVISION',
      metadataVersion: 1, revisionId: 'not-allowed' }), { status: 200 })));
    await expect(getProjectDetail(id)).rejects.toMatchObject({
      status: 200, message: 'The application returned an unexpected project detail.',
    });
  });

  it('does not send a malformed project identifier to the API', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    await expect(getProjectDetail('not-a-uuid')).rejects.toBeInstanceOf(AuthApiError);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('renames with CSRF and the server version, and validates the metadata-only response', async () => {
    const id = '50000000-0000-4000-8000-000000000001';
    const calls: Array<[string, RequestInit | undefined]> = [];
    vi.stubGlobal('fetch', vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
      const url = String(input); calls.push([url, init]);
      if (url === '/api/v1/auth/csrf') return new Response(JSON.stringify({ csrfToken: 'b'.repeat(43) }), { status: 200 });
      return new Response(JSON.stringify({ projectId: id, name: 'Renamed', metadataVersion: 2,
        currentVersion: 3, updatedAt: '2026-12-14T12:00:00Z' }), { status: 200 });
    }));
    const renamed = await renameProject(id, 1, 'Renamed');
    expect(renamed).toMatchObject({ projectId: id, name: 'Renamed', metadataVersion: 2, currentVersion: 3 });
    const [url, init] = calls[1];
    expect(url).toBe(`/api/v1/projects/${id}`);
    expect(init?.method).toBe('PATCH');
    expect(init?.credentials).toBe('same-origin');
    expect(init?.cache).toBe('no-store');
    expect((init?.headers as Record<string, string>)['X-CSRF-TOKEN']).toBe('b'.repeat(43));
    expect(JSON.parse(String(init?.body))).toEqual({ expectedMetadataVersion: 1, name: 'Renamed' });
  });
});
