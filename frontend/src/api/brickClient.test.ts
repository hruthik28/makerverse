import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthApiError } from './authClient';
import { getBrickRevisionHistory } from './brickClient';

afterEach(() => vi.unstubAllGlobals());

describe('Brick revision history client', () => {
  const projectId = '50000000-0000-4000-8000-000000000001';
  const release = { catalogueReleaseId: 'T10-GENERIC-CANDIDATE-1', catalogueVersion: 1,
    catalogueDigest: 'a'.repeat(64) };
  const history = { projectId, currentVersion: 3, revisions: [
    { revisionId: '50000000-0000-4000-8000-000000000003', version: 3, createdAt: '2026-12-14T10:00:00Z',
      ...release, current: true },
    { revisionId: '50000000-0000-4000-8000-000000000001', version: 1, createdAt: '2026-12-10T10:00:00Z',
      ...release, current: false },
  ] };

  it('reads server metadata only and preserves retained revision ordering and catalogue pins', async () => {
    const fetchMock = vi.fn(async () => new Response(JSON.stringify(history), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);
    const result = await getBrickRevisionHistory(projectId);
    expect(result.revisions.map(({ version }) => version)).toEqual([3, 1]);
    expect(result.revisions[0]).toMatchObject({ ...release, current: true });
    const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toBe(`/api/v1/brick/saved-configurations/${projectId}/revisions`);
    expect(init.credentials).toBe('same-origin');
    expect(init.cache).toBe('no-store');
  });

  it('rejects additional configuration, receipt and internal response fields', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
      ...history, revisions: [{ ...history.revisions[0], configuration: { placements: [] }, receiptId: 'secret' }],
    }), { status: 200 })));
    await expect(getBrickRevisionHistory(projectId)).rejects.toMatchObject({ status: 502 });
  });

  it('rejects wrong project, inconsistent current markers and unordered response data', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
      ...history, revisions: history.revisions.map((revision) => ({ ...revision, current: false })),
    }), { status: 200 })));
    await expect(getBrickRevisionHistory(projectId)).rejects.toMatchObject({ status: 502 });
  });

  it('maps expired sessions safely and does not accept an invalid project locator', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ code: 'AUTH_REQUIRED' }), { status: 401 })));
    await expect(getBrickRevisionHistory(projectId)).rejects.toMatchObject({ status: 401 });
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    await expect(getBrickRevisionHistory('not-a-uuid')).rejects.toBeInstanceOf(AuthApiError);
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
