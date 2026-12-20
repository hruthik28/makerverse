import { describe, expect, it } from 'vitest';
import { disposableBrickExportUiEnabled, disposableListingUiEnabled, isLiveProjectListingRoute, liveBrickRevisionHistoryProjectId,
  liveBrickRevisionSelection, liveProjectDetailId } from './listingFeature';

describe('disposable project listing frontend gate', () => {
  it('requires an explicit disposable project for saved Brick export controls', () => {
    expect(disposableBrickExportUiEnabled(undefined, 'true')).toBe(false);
    expect(disposableBrickExportUiEnabled('makerverse-e2e-test', undefined)).toBe(false);
    expect(disposableBrickExportUiEnabled('makerverse-e2e-test', 'false')).toBe(false);
    expect(disposableBrickExportUiEnabled('makerverse-e2e-test', 'true')).toBe(true);
  });

  it('requires both the unique disposable project and explicit enablement', () => {
    expect(disposableListingUiEnabled(undefined, 'true')).toBe(false);
    expect(disposableListingUiEnabled('makerverse-e2e-test', undefined)).toBe(false);
    expect(disposableListingUiEnabled('makerverse-e2e-test', 'false')).toBe(false);
    expect(disposableListingUiEnabled('makerverse-e2e-test', 'true')).toBe(true);
  });

  it('requires the explicit live dashboard route after the feature gate is enabled', () => {
    expect(isLiveProjectListingRoute('#/projects', true)).toBe(false);
    expect(isLiveProjectListingRoute('#/projects?mode=live', false)).toBe(false);
    expect(isLiveProjectListingRoute('#/projects?mode=live', true)).toBe(true);
    expect(isLiveProjectListingRoute('#/workspace/p1/paper?mode=live', true)).toBe(false);
  });

  it('accepts only a canonical project detail path under the explicit live route gate', () => {
    const id = '50000000-0000-4000-8000-000000000001';
    expect(liveProjectDetailId(`#/projects/${id}?mode=live`, true)).toBe(id);
    expect(liveProjectDetailId(`#/projects/${id}?mode=live`, false)).toBeNull();
    expect(liveProjectDetailId(`#/projects/not-an-id?mode=live`, true)).toBeNull();
    expect(liveProjectDetailId(`#/projects/${id}?mode=live&ownerId=spoof`, true)).toBeNull();
    expect(liveProjectDetailId(`#/projects/${id}?mode=live&mode=live`, true)).toBeNull();
  });

  it('accepts Brick history only under the live disposable view and exact canonical route', () => {
    const id = '50000000-0000-4000-8000-000000000001';
    expect(liveBrickRevisionHistoryProjectId(`#/brick/projects/${id}/revisions?mode=live`, true)).toBe(id);
    expect(liveBrickRevisionHistoryProjectId(`#/brick/projects/${id}/revisions?mode=live`, false)).toBeNull();
    expect(liveBrickRevisionHistoryProjectId(`#/brick/projects/${id}/revisions`, true)).toBeNull();
    expect(liveBrickRevisionHistoryProjectId(`#/book/projects/${id}/revisions?mode=live`, true)).toBeNull();
    expect(liveBrickRevisionHistoryProjectId(`#/brick/projects/${id}/revisions?mode=live&ownerId=x`, true)).toBeNull();
  });

  it('accepts only an exact revision selection under the live disposable view gate', () => {
    const projectId = '50000000-0000-4000-8000-000000000001';
    const revisionId = '50000000-0000-4000-8000-000000000002';
    const route = `#/brick/projects/${projectId}/revisions/2/${revisionId}?mode=live`;
    expect(liveBrickRevisionSelection(route, true)).toEqual({ projectId, version: 2, revisionId });
    expect(liveBrickRevisionSelection(route, false)).toBeNull();
    expect(liveBrickRevisionSelection(route.replace('/2/', '/02/'), true)).toBeNull();
    expect(liveBrickRevisionSelection(route.replace(revisionId, 'not-a-uuid'), true)).toBeNull();
    expect(liveBrickRevisionSelection(`${route}&ownerId=spoof`, true)).toBeNull();
    expect(liveBrickRevisionSelection(route.replace('?mode=live', ''), true)).toBeNull();
  });
});
