/** Parse a navigation hint. The server still authorizes every revision read. */
export function savedProjectSelection(hash: string): { projectId: string; revision: string } | null {
  const [path, query = ''] = hash.split('?', 2);
  if (path !== '#/book-calculation' && path !== '#/brick-calculation') return null;
  const params = new URLSearchParams(query);
  if ([...params.keys()].length !== 2 || params.getAll('projectId').length !== 1 || params.getAll('revision').length !== 1) return null;
  const projectId = params.get('projectId') ?? '';
  const revision = params.get('revision') ?? '';
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(projectId)
    || !/^[1-9][0-9]*$/.test(revision) || !Number.isSafeInteger(Number(revision))) return null;
  return { projectId, revision };
}
