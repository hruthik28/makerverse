import { describe, expect, it, vi } from 'vitest';
import { getBrickRevisionHistory } from '../src/api/brickClient';

describe('Brick history locator and response', () => {
  const projectId = '50000000-0000-4000-8000-000000000001';
  const revision = {
    revisionId: '50000000-0000-4000-8000-000000000002', version: 1,
    createdAt: '2026-12-14T09:00:00Z', catalogueReleaseId: 'T10-GENERIC-CANDIDATE-1',
    catalogueVersion: 1, catalogueDigest: 'a'.repeat(64), current: true,
  };

  it('rejects invalid project locators before sending a request', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    await expect(getBrickRevisionHistory('../other')).rejects.toMatchObject({ status: 400 });
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('returns only verified project-scoped revision metadata', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
      projectId, currentVersion: 1, revisions: [revision],
    }), { status: 200 })));
    await expect(getBrickRevisionHistory(projectId)).resolves.toMatchObject({
      projectId, currentVersion: 1, revisions: [revision],
    });
  });

  it('rejects substituted project and inconsistent current markers', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
      projectId, currentVersion: 2, revisions: [revision],
    }), { status: 200 })));
    await expect(getBrickRevisionHistory(projectId)).rejects.toMatchObject({ status: 502 });
  });
});
