import { afterEach, describe, expect, it, vi } from 'vitest';
import { authClient } from '../src/api/authClient';
import { reopenBook } from '../src/api/bookClient';

describe('Book revision identity', () => {
  const projectId = '50000000-0000-4000-8000-000000000001';
  const revision = { projectId, revisionId: '50000000-0000-4000-8000-000000000002',
    revisionVersion: 2, currentVersion: 3, current: false };
  afterEach(() => vi.restoreAllMocks());

  it('accepts the requested retained revision and rejects mismatched responses', async () => {
    const read = vi.spyOn(authClient, 'getAuthenticatedJson');
    read.mockResolvedValueOnce(revision);
    await expect(reopenBook(projectId, 2)).resolves.toEqual(revision);
    for (const value of [{ ...revision, projectId: 'another-project' },
      { ...revision, revisionVersion: 1 }, { ...revision, current: true },
      { ...revision, currentVersion: 1 }, { ...revision, revisionId: '' }]) {
      read.mockResolvedValueOnce(value);
      await expect(reopenBook(projectId, 2)).rejects.toThrow('could not be verified');
    }
  });
});
