import { describe, expect, it } from 'vitest';
import { brickRevisionSelectionHash, liveBrickRevisionSelection } from '../src/projects/listingFeature';

describe('Brick exact-revision route', () => {
  it('accepts the selected project, canonical version and revision ID only in the opted-in live view', () => {
    const projectId = '50000000-0000-4000-8000-000000000001';
    const revisionId = '50000000-0000-4000-8000-000000000002';
    const route = `#/brick/projects/${projectId}/revisions/2/${revisionId}?mode=live`;
    expect(liveBrickRevisionSelection(route, true)).toEqual({ projectId, version: 2, revisionId });
    expect(liveBrickRevisionSelection(route, false)).toBeNull();
    expect(liveBrickRevisionSelection(route.replace('/2/', '/02/'), true)).toBeNull();
    expect(liveBrickRevisionSelection(route.replace(revisionId, 'not-a-uuid'), true)).toBeNull();
    expect(liveBrickRevisionSelection(`${route}&ownerId=spoof`, true)).toBeNull();
    expect(liveBrickRevisionSelection(route.replace('?mode=live', ''), true)).toBeNull();
    expect(brickRevisionSelectionHash({ projectId, version: 2, revisionId })).toBe(route);
  });
});
