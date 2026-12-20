import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthApiError } from '../src/api/authClient';
import { reopenBrickRevision } from '../src/api/brickClient';

afterEach(() => vi.unstubAllGlobals());

describe('exact Brick revision reopen client', () => {
  const projectId = '50000000-0000-4000-8000-000000000001';
  const revisionId = '50000000-0000-4000-8000-000000000002';
  const response = { projectId, name: 'Structure', currentVersion: 3, revisionVersion: 2, revisionId,
    createdAt: '2026-12-14T09:00:00Z', current: false, catalogueDigest: 'a'.repeat(64),
    configuration: { studio: 'BRICK', catalogueVersion: 1, catalogueRelease: 'T10-GENERIC-CANDIDATE-1', gridUnit: null, placements: [], inventory: [] },
    calculation: { catalogueRelease: 'T10-GENERIC-CANDIDATE-1' } };

  it('preserves the selected exact historical revision returned by the server', async () => {
    const fetchMock = vi.fn(async () => new Response(JSON.stringify(response), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);
    await expect(reopenBrickRevision(projectId, 2, revisionId)).resolves.toMatchObject({
      projectId, revisionVersion: 2, revisionId, current: false, catalogueDigest: 'a'.repeat(64),
    });
    expect(fetchMock.mock.calls[0]?.[0]).toBe(`/api/v1/brick/saved-configurations/${projectId}/revisions/2`);
  });

  it('rejects a substituted revision instead of silently showing a different one', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ ...response, revisionVersion: 3 }), { status: 200 })));
    await expect(reopenBrickRevision(projectId, 2, revisionId)).rejects.toMatchObject({ status: 502 });
  });

  it('rejects a revision ID that differs from the selected history record', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ ...response,
      revisionId: '50000000-0000-4000-8000-000000000003' }), { status: 200 })));
    await expect(reopenBrickRevision(projectId, 2, revisionId)).rejects.toMatchObject({ status: 502 });
  });

  it('rejects missing or inconsistent immutable revision metadata', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ ...response,
      catalogueDigest: 'invalid', current: true }), { status: 200 })));
    await expect(reopenBrickRevision(projectId, 2, revisionId)).rejects.toMatchObject({ status: 502 });
  });

  it('does not make a request for an invalid exact-revision locator', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    await expect(reopenBrickRevision(projectId, 0, revisionId)).rejects.toBeInstanceOf(AuthApiError);
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
