export function disposableListingUiEnabled(disposableProject: string | undefined, explicitFlag: string | undefined) {
  return Boolean(disposableProject?.trim()) && explicitFlag === 'true';
}

export function disposableBrickExportUiEnabled(disposableProject: string | undefined, explicitFlag: string | undefined) {
  return Boolean(disposableProject?.trim()) && explicitFlag === 'true';
}

export function isLiveProjectListingRoute(hash: string, featureEnabled: boolean) {
  if (!featureEnabled) return false;
  const [path, query = ''] = hash.replace(/^#/, '').split('?', 2);
  return (path === '/projects' || path === '/projects/')
    && new URLSearchParams(query).get('mode') === 'live';
}

export function liveProjectDetailId(hash: string, featureEnabled: boolean): string | null {
  if (!featureEnabled) return null;
  const [path, query = ''] = hash.replace(/^#/, '').split('?', 2);
  const segments = path.split('/').filter(Boolean);
  const params = new URLSearchParams(query);
  if (segments.length !== 2 || segments[0] !== 'projects'
    || !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(segments[1])
    || params.getAll('mode').length !== 1 || params.get('mode') !== 'live' || [...params.keys()].some((key) => key !== 'mode')) {
    return null;
  }
  return segments[1];
}

export function liveBrickRevisionHistoryProjectId(hash: string, featureEnabled: boolean): string | null {
  if (!featureEnabled) return null;
  const [path, query = ''] = hash.replace(/^#/, '').split('?', 2);
  const segments = path.split('/').filter(Boolean);
  const params = new URLSearchParams(query);
  if (segments.length !== 4 || segments[0] !== 'brick' || segments[1] !== 'projects'
    || !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(segments[2])
    || segments[3] !== 'revisions' || params.getAll('mode').length !== 1 || params.get('mode') !== 'live'
    || [...params.keys()].some((key) => key !== 'mode')) {
    return null;
  }
  return segments[2];
}

export type BrickRevisionSelection = { projectId: string; version: number; revisionId: string };

export function liveBrickRevisionSelection(hash: string, featureEnabled: boolean): BrickRevisionSelection | null {
  if (!featureEnabled) return null;
  const [path, query = ''] = hash.replace(/^#/, '').split('?', 2);
  const segments = path.split('/').filter(Boolean);
  const params = new URLSearchParams(query);
  const version = segments.length === 6 && /^(?:[1-9][0-9]*)$/.test(segments[4]) ? Number(segments[4]) : NaN;
  if (segments.length !== 6 || segments[0] !== 'brick' || segments[1] !== 'projects'
    || !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(segments[2])
    || segments[3] !== 'revisions' || !Number.isSafeInteger(version)
    || !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(segments[5])
    || params.getAll('mode').length !== 1 || params.get('mode') !== 'live'
    || [...params.keys()].some((key) => key !== 'mode')) {
    return null;
  }
  return { projectId: segments[2], version, revisionId: segments[5] };
}

export function brickRevisionSelectionHash(selection: BrickRevisionSelection) {
  return `#/brick/projects/${selection.projectId}/revisions/${selection.version}/${selection.revisionId}?mode=live`;
}
