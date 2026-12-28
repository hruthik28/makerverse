import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthApiError, authClient } from '../src/api/authClient';
import { createWorkflow, getSharing, getWorkflows, grantAccess, revokeAccess, transitionWorkflow } from '../src/api/sharedClient';

afterEach(() => vi.restoreAllMocks());
const project = '50000000-0000-4000-8000-000000000001';
const member = '50000000-0000-4000-8000-000000000002';
const item = { id: member, title: 'Review', state: 'OPEN' as const, version: 1, updatedAt: '2026-12-01T00:00:00Z' };

describe('shared project client', () => {
  it('validates roles and rejects malformed server data', async () => {
    const get = vi.spyOn(authClient, 'getAuthenticatedJson').mockResolvedValueOnce({
      role: 'OWNER', members: [{ userId: member, role: 'EDITOR' }],
    });
    expect(await getSharing(project)).toEqual({ role: 'OWNER', members: [{ userId: member, role: 'EDITOR' }] });
    expect(get).toHaveBeenCalledWith(`/api/v1/projects/${project}/sharing`, undefined);
    get.mockResolvedValueOnce({ role: 'OWNER', members: [{ userId: member, role: 'ADMIN' }] });
    await expect(getSharing(project)).rejects.toBeInstanceOf(AuthApiError);
  });
  it('rejects invalid project IDs and workflow versions before use', async () => {
    const get = vi.spyOn(authClient, 'getAuthenticatedJson').mockResolvedValue({ items: [{ ...item, version: 0 }] });
    await expect(getWorkflows('../other')).rejects.toBeInstanceOf(AuthApiError);
    expect(get).not.toHaveBeenCalled();
    await expect(getWorkflows(project)).rejects.toBeInstanceOf(AuthApiError);
  });
  it('uses authenticated mutation helpers and sends optimistic workflow version', async () => {
    const post = vi.spyOn(authClient, 'postAuthenticatedJson').mockResolvedValue({});
    const patch = vi.spyOn(authClient, 'patchAuthenticatedJson').mockResolvedValue({});
    const remove = vi.spyOn(authClient, 'deleteAuthenticated').mockResolvedValue();
    await grantAccess(project, ' user@example.test ', 'EDITOR');
    await createWorkflow(project, ' Review ', member);
    await transitionWorkflow(project, item, 'IN_PROGRESS');
    await revokeAccess(project, member);
    expect(post).toHaveBeenCalledWith(`/api/v1/projects/${project}/sharing`, { email: 'user@example.test', role: 'EDITOR' });
    expect(post).toHaveBeenCalledWith(`/api/v1/projects/${project}/workflow`, { operationId: member, title: 'Review' });
    expect(patch).toHaveBeenCalledWith(`/api/v1/projects/${project}/workflow/${member}`, { state: 'IN_PROGRESS', version: 1 });
    expect(remove).toHaveBeenCalledWith(`/api/v1/projects/${project}/sharing/${member}`);
  });
});

