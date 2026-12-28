import { useRef, useState } from 'react';
import { AuthApiError, authClient } from '../api/authClient';

type Studio = 'BOOK' | 'BRICK' | 'PAPER';
type Operation = { operationId: string; expectedVersion: number; sourceVersion: number; confirmed: true; deadline: string };

export default function RestoreRevisionButton({ studio, projectId, sourceVersion, currentVersion, onRestored }: {
  studio: Studio; projectId: string; sourceVersion: number; currentVersion: number; onRestored: (version: number) => void;
}) {
  const pending = useRef<Operation | null>(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [uncertain, setUncertain] = useState(false);
  async function restore() {
    if (!pending.current) {
      if (!window.confirm(`Restore revision ${sourceVersion} as a new revision? Existing history will be retained.`)) return;
      const deadline = new Date(Date.now() + 120_000).toISOString()
        .replace(/\.(\d{3})Z$/, (_, ms: string) => '.' + ms + '000Z');
      pending.current = { operationId: crypto.randomUUID(), expectedVersion: currentVersion, sourceVersion, confirmed: true, deadline };
    }
    const op = pending.current;
    setBusy(true); setMessage('');
    try {
      const result = await authClient.postAuthenticatedJson<{ version: number }>(
        `/api/v1/studio-workflow/${studio}/projects/${projectId}/restore`,
        { operationId: op.operationId, expectedVersion: op.expectedVersion, sourceVersion: op.sourceVersion, confirmed: true }, op.deadline);
      pending.current = null; setUncertain(false); setMessage(`Restored as revision ${result.version}.`);
      onRestored(result.version);
    } catch (error) {
      if (error instanceof AuthApiError && error.status >= 400 && error.status < 500 && error.status !== 429) {
        pending.current = null; setUncertain(false);
        setMessage(error.status === 409 ? 'The current revision changed. Reload before restoring.' : error.message);
      } else {
        setUncertain(true); setMessage('Restore outcome uncertain. Retry to recover the same operation.');
      }
    } finally { setBusy(false); }
  }
  return <section aria-label="Restore historical revision">
    <p>Restore this revision as a new revision. Existing history is retained.</p>
    <button type="button" disabled={busy} onClick={() => void restore()}>{uncertain ? 'Retry restore' : 'Restore as new revision'}</button>
    {message && <p role="status">{message}</p>}
  </section>;
}
