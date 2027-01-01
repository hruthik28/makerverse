import { afterEach, expect, it, vi } from 'vitest';
import { authClient } from '../src/api/authClient';
import { createSavedBrickConfiguration, saveBrickRevision } from '../src/api/brickClient';

afterEach(() => vi.restoreAllMocks());

it('sends stable mutation identities and deadlines for create and save', async () => {
  const post = vi.spyOn(authClient, 'postAuthenticatedJson').mockResolvedValue({});
  const input = { configuration: { studio: 'BRICK' as const, catalogueVersion: 1, placements: [], inventory: [] } };
  const deadline = '2027-01-01T00:02:00.000000Z';
  await createSavedBrickConfiguration(input, 'create-id', deadline);
  await saveBrickRevision('project-id', 2, input, 'save-id', deadline);
  expect(post).toHaveBeenNthCalledWith(1, '/api/v1/brick/saved-configurations', { operationId: 'create-id', ...input }, deadline);
  expect(post).toHaveBeenNthCalledWith(2, '/api/v1/brick/saved-configurations/project-id/revisions',
    { requestId: 'save-id', expectedVersion: 2, ...input }, deadline);
});
