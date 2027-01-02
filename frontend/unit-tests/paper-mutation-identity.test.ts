import { afterEach, describe, expect, it, vi } from 'vitest';
import { authClient } from '../src/api/authClient';
import { createPaper, savePaperCanvasV2, type PaperCanvasV2 } from '../src/api/paperClient';

const projectId = '50000000-0000-4000-8000-000000000001';
const operationId = '50000000-0000-4000-8000-000000000002';
const deadline = '2027-01-02T12:00:00.000000Z';
const canvas: PaperCanvasV2 = {
  studio: 'PAPER', sheet: { widthUm: 210000, heightUm: 297000, topUm: 5000, rightUm: 5000, bottomUm: 5000, leftUm: 5000 },
  objects: [{ id: operationId, modelFamily: 'CUBE', dimensions: { unit: 'mm', parameters: { edge: '25.0' } },
    centerXUm: 105000, centerYUm: 148500, quarterTurns: 0, foldStage: 0, foldDirection: 'MOUNTAIN' }],
};

afterEach(() => vi.restoreAllMocks());

describe('Paper mutation identity', () => {
  it('recognizes a replayed create only for the original operation', async () => {
    const post = vi.spyOn(authClient, 'postAuthenticatedJson');
    post.mockResolvedValueOnce({ operationId, projectId, state: 'ACTIVE' });
    await expect(createPaper('Paper', operationId, deadline)).resolves.toEqual({ projectId, name: 'Paper', version: 1 });
    expect(post).toHaveBeenCalledWith('/api/v1/projects', { operationId, name: 'Paper', studio: 'PAPER' }, deadline);
    post.mockResolvedValueOnce({ operationId: 'other', projectId, state: 'ACTIVE' });
    await expect(createPaper('Paper', operationId, deadline)).rejects.toThrow('could not be verified');
  });

  it('reuses the caller identity and deadline and rejects mismatched revision responses', async () => {
    const post = vi.spyOn(authClient, 'postAuthenticatedJson');
    const saved = { projectId, revisionId: operationId, version: 2, configuration: canvas };
    post.mockResolvedValueOnce(saved).mockResolvedValueOnce({ ...saved, version: 3 });
    await expect(savePaperCanvasV2(projectId, 1, canvas, operationId, deadline)).resolves.toEqual(saved);
    await expect(savePaperCanvasV2(projectId, 1, canvas, operationId, deadline)).rejects.toThrow('could not be verified');
    expect(post.mock.calls[0]).toEqual(post.mock.calls[1]);
    expect(post.mock.calls[0][1]).toMatchObject({ requestId: operationId, expectedVersion: 1, configuration: canvas });
    expect(post.mock.calls[0][2]).toBe(deadline);
  });
});
