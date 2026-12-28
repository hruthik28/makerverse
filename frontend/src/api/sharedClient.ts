import { AuthApiError, authClient } from './authClient';

export type SharedRole = 'OWNER' | 'VIEWER' | 'EDITOR';
export type SharedMember = { userId: string; role: 'VIEWER' | 'EDITOR' };
export type Sharing = { role: SharedRole; members: SharedMember[] };
export type Assistance = { id: string; authorId: string; message: string; createdAt: string };
export type Workflow = { id: string; title: string; state: 'OPEN' | 'IN_PROGRESS' | 'DONE'; version: number; updatedAt: string };
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const record = (v: unknown): v is Record<string, unknown> => typeof v === 'object' && v !== null && !Array.isArray(v);
const date = (v: unknown): v is string => typeof v === 'string' && !Number.isNaN(Date.parse(v));
const invalid = (): never => { throw new AuthApiError(502, 'The application returned an unexpected shared project response.'); };
function base(id: string) {
  if (!uuid.test(id)) throw new AuthApiError(400, 'Invalid project identifier.');
  return `/api/v1/projects/${id}`;
}
function itemId(id: string) {
  if (!uuid.test(id)) throw new AuthApiError(400, 'Invalid item identifier.');
  return id;
}
export async function getSharing(id: string, signal?: AbortSignal): Promise<Sharing> {
  const v = await authClient.getAuthenticatedJson<unknown>(base(id) + '/sharing', signal);
  if (!record(v) || !['OWNER', 'VIEWER', 'EDITOR'].includes(String(v.role)) || !Array.isArray(v.members)) return invalid();
  const members = v.members.map((m): SharedMember => {
    if (!record(m) || typeof m.userId !== 'string' || !uuid.test(m.userId) || !['VIEWER', 'EDITOR'].includes(String(m.role))) return invalid();
    return { userId: m.userId, role: m.role as SharedMember['role'] };
  });
  return { role: v.role as SharedRole, members };
}
export async function grantAccess(id: string, email: string, role: SharedMember['role']) {
  await authClient.postAuthenticatedJson(base(id) + '/sharing', { email: email.trim(), role });
}
export async function revokeAccess(id: string, userId: string) {
  await authClient.deleteAuthenticated(base(id) + '/sharing/' + itemId(userId));
}
export async function getAssistance(id: string, signal?: AbortSignal): Promise<Assistance[]> {
  const v = await authClient.getAuthenticatedJson<unknown>(base(id) + '/assistance', signal);
  if (!record(v) || !Array.isArray(v.items)) return invalid();
  return v.items.map((a): Assistance => {
    if (!record(a) || typeof a.id !== 'string' || typeof a.authorId !== 'string'
      || typeof a.message !== 'string' || !date(a.createdAt)) return invalid();
    return { id: a.id, authorId: a.authorId, message: a.message, createdAt: a.createdAt };
  });
}
export async function postAssistance(id: string, message: string, operationId: string) {
  await authClient.postAuthenticatedJson(base(id) + '/assistance', { operationId: itemId(operationId), message: message.trim() });
}
function parseWorkflow(v: unknown): Workflow {
  if (!record(v) || typeof v.id !== 'string' || !uuid.test(v.id) || typeof v.title !== 'string'
    || !['OPEN', 'IN_PROGRESS', 'DONE'].includes(String(v.state)) || !Number.isSafeInteger(v.version)
    || Number(v.version) < 1 || !date(v.updatedAt)) return invalid();
  return { id: v.id, title: v.title, state: v.state as Workflow['state'], version: Number(v.version), updatedAt: v.updatedAt };
}
export async function getWorkflows(id: string, signal?: AbortSignal): Promise<Workflow[]> {
  const v = await authClient.getAuthenticatedJson<unknown>(base(id) + '/workflow', signal);
  if (!record(v) || !Array.isArray(v.items)) return invalid();
  return v.items.map(parseWorkflow);
}
export async function createWorkflow(id: string, title: string, operationId: string) {
  await authClient.postAuthenticatedJson(base(id) + '/workflow', { operationId: itemId(operationId), title: title.trim() });
}
export async function transitionWorkflow(id: string, workflow: Workflow, state: Workflow['state']) {
  await authClient.patchAuthenticatedJson(base(id) + '/workflow/' + itemId(workflow.id), { state, version: workflow.version });
}
