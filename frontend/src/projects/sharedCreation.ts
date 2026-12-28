export type Kind = 'assistance' | 'workflow';
type Pending = { operationId: string; digest: string };

function storageKey(projectId: string, kind: Kind) {
  return `makerverse:shared-create:${projectId}:${kind}`;
}

export function hasPendingSharedCreation(projectId: string, kind: Kind) {
  return sessionStorage.getItem(storageKey(projectId, kind)) !== null;
}

export function discardSharedCreation(projectId: string, kind: Kind) {
  sessionStorage.removeItem(storageKey(projectId, kind));
}

// Retain the operation across refreshes without storing the message or title.
export async function runSharedCreation(projectId: string, kind: Kind, text: string,
  send: (operationId: string) => Promise<void>): Promise<void> {
  const key = storageKey(projectId, kind);
  const bytes = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text.trim().normalize('NFC')));
  const digest = Array.from(new Uint8Array(bytes), byte => byte.toString(16).padStart(2, '0')).join('');
  const raw = sessionStorage.getItem(key);
  let pending: Pending;
  if (raw) {
    try { pending = JSON.parse(raw) as Pending; } catch { throw new Error('The pending operation could not be read.'); }
    if (!pending || typeof pending.operationId !== 'string' || pending.digest !== digest)
      throw new Error('Retry the original text to resolve the pending creation.');
  } else {
    pending = { operationId: crypto.randomUUID(), digest };
    sessionStorage.setItem(key, JSON.stringify(pending));
  }
  await send(pending.operationId);
  sessionStorage.removeItem(key);
}
