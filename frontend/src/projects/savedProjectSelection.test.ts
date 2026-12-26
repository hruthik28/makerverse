import { describe, expect, it } from 'vitest';
import { savedProjectSelection } from './savedProjectSelection';

describe('saved project navigation', () => {
  const id = '123e4567-e89b-42d3-a456-426614174000';
  it('accepts a canonical project and revision for each supported studio', () => {
    for (const studio of ['book', 'brick']) {
      expect(savedProjectSelection(`#/${studio}-calculation?projectId=${id}&revision=128`))
        .toEqual({ projectId: id, revision: '128' });
    }
  });
  it('rejects ambiguous or invalid navigation hints', () => {
    for (const query of [`projectId=${id}&revision=0`, `projectId=${id}&revision=1&revision=2`,
      'projectId=bad&revision=1', `projectId=${id}&revision=9007199254740992`]) {
      expect(savedProjectSelection(`#/book-calculation?${query}`)).toBeNull();
    }
    expect(savedProjectSelection(`#/paper-calculation?projectId=${id}&revision=1`)).toBeNull();
  });
});
