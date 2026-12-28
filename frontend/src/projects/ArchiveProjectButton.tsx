import { useRef, useState } from 'react';
import { AuthApiError, authClient } from '../api/authClient';

export default function ArchiveProjectButton({ projectId, metadataVersion }: { projectId: string; metadataVersion: number }) {
  const pending = useRef<{ operationId: string; expectedMetadataVersion: number; deadline: string } | null>(null);
  const [busy, setBusy] = useState(false);
  const [uncertain, setUncertain] = useState(false);
  const [message, setMessage] = useState('');
  async function archive() {
    if (!pending.current) {
      if (!window.confirm('Archive this project? It will leave the active list. Revisions and audit records will be retained.')) return;
      const deadline = new Date(Date.now() + 120_000).toISOString()
        .replace(/\.(\d{3})Z$/, (_, ms: string) => '.' + ms + '000Z');
      pending.current = { operationId: crypto.randomUUID(), expectedMetadataVersion: metadataVersion, deadline };
    }
    const op = pending.current;
    setBusy(true); setMessage('');
    try {
      await authClient.postAuthenticatedJson(`/api/v1/studio-workflow/projects/${projectId}/archive`,
        { operationId: op.operationId, expectedMetadataVersion: op.expectedMetadataVersion, confirmed: true }, op.deadline);
      pending.current = null; setUncertain(false); window.location.hash = '#/projects?mode=live';
    } catch (error) {
      if (error instanceof AuthApiError && error.status >= 400 && error.status < 500 && error.status !== 429) {
        pending.current = null; setUncertain(false); setMessage('Archive rejected. Reload project details before retrying.');
      } else {
        setUncertain(true); setMessage('Archive outcome uncertain. Retry the same operation.');
      }
    } finally { setBusy(false); }
  }
  return <section aria-label="Archive project"><p>Archiving retains saved revisions and operation receipts.</p>
    <button type="button" disabled={busy} onClick={() => void archive()}>{uncertain ? 'Retry archive' : 'Archive project'}</button>
    {message && <p role="status">{message}</p>}
  </section>;
}
