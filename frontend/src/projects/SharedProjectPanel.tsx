import { useEffect, useState } from 'react';
import { AuthApiError } from '../api/authClient';
import { createWorkflow, getAssistance, getSharing, getWorkflows, grantAccess, postAssistance,
  revokeAccess, transitionWorkflow, type Assistance, type Sharing, type SharedMember, type Workflow } from '../api/sharedClient';
import { discardSharedCreation, hasPendingSharedCreation, runSharedCreation, type Kind } from './sharedCreation';
import './shared-project.css';

export default function SharedProjectPanel({ projectId, onRole }: {
  projectId: string; onRole: (role: Sharing['role'] | null) => void;
}) {
  const [sharing, setSharing] = useState<Sharing | null>(null);
  const [messages, setMessages] = useState<Assistance[]>([]);
  const [workflows, setWorkflows] = useState<Workflow[]>([]);
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [email, setEmail] = useState('');
  const [role, setRole] = useState<SharedMember['role']>('VIEWER');
  const [message, setMessage] = useState('');
  const [title, setTitle] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true); setSharing(null); setError(''); onRole(null);
    Promise.all([getSharing(projectId, controller.signal), getAssistance(projectId, controller.signal),
      getWorkflows(projectId, controller.signal)]).then(([s, a, w]) => {
      if (!controller.signal.aborted) { setSharing(s); onRole(s.role); setMessages(a); setWorkflows(w); }
    }).catch((reason: unknown) => {
      if (!controller.signal.aborted) setError(reason instanceof AuthApiError && reason.status === 401
        ? 'Your session expired. Sign in again.' : 'Shared project data could not be loaded.');
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [projectId, revision, onRole]);

  async function mutate(action: () => Promise<void>, success: string) {
    if (busy) return;
    setBusy(true); setError(''); setNotice('');
    try { await action(); setNotice(success); setRevision(v => v + 1); }
    catch (reason) {
      setError(reason instanceof AuthApiError && reason.status === 409
        ? 'The project changed. Reload before trying again.'
        : reason instanceof AuthApiError && reason.status === 401
          ? 'Your session expired. Sign in again.' : 'The outcome may be unknown. Retry the same message or title to check the original creation.');
    } finally { setBusy(false); }
  }
  const reload = () => { setNotice(''); setRevision(v => v + 1); };
  function discardPending(kind: Kind) {
    if (!window.confirm('This creation may already have succeeded. Check the current list before discarding its retry identity. Discard it?')) return;
    discardSharedCreation(projectId, kind);
    setError(''); setNotice('Retry identity discarded. Refresh the list to check for an existing item.');
    setRevision(v => v + 1);
  }

  return <section className="shared-project-panel" aria-labelledby="shared-project-heading">
    <h2 id="shared-project-heading">Project collaboration</h2>
    {loading && <p role="status">Loading collaboration…</p>}
    {error && <div role="alert"><p>{error}</p><button type="button" className="button button--secondary" onClick={reload}>Reload collaboration</button></div>}
    {notice && <p role="status">{notice}</p>}
    {(['assistance', 'workflow'] as const).map(kind => hasPendingSharedCreation(projectId, kind) && <div key={kind}>
      <p>A {kind} creation is pending. Retry the original text to resolve it, or check the list before discarding its retry identity.</p>
      <button type="button" disabled={busy} onClick={() => discardPending(kind)}>Discard {kind} retry identity</button>
    </div>)}

    {!loading && sharing && <>
      <p>Your access: {sharing.role}</p>
      <h3>Shared access</h3>
      {sharing.members.length === 0 ? <p>No additional members.</p> : <ul>{sharing.members.map(m =>
        <li key={m.userId}>{m.userId} · {m.role} {sharing.role === 'OWNER' &&
          <button type="button" disabled={busy} onClick={() => void mutate(() => revokeAccess(projectId, m.userId), 'Access revoked.')}>
            Revoke access for {m.userId}</button>}</li>)}</ul>}
      {sharing.role === 'OWNER' && <form onSubmit={e => { e.preventDefault(); void mutate(async () => {
        await grantAccess(projectId, email, role); setEmail('');
      }, 'Access updated.'); }}>
        <label>Email address <input type="email" required maxLength={254} value={email} onChange={e => setEmail(e.target.value)} /></label>
        <label>Access role <select value={role} onChange={e => setRole(e.target.value as SharedMember['role'])}>
          <option value="VIEWER">Viewer</option><option value="EDITOR">Editor</option></select></label>
        <button className="button button--secondary" disabled={busy || !email.trim()}>Grant access</button>
      </form>}
      <h3>Shared assistance</h3>
      {messages.length === 0 ? <p>No assistance messages yet.</p> : <ul>{messages.map(m =>
        <li key={m.id}><p>{m.message}</p><small>{m.authorId} · <time dateTime={m.createdAt}>{new Date(m.createdAt).toLocaleString()}</time></small></li>)}</ul>}
      <form onSubmit={e => { e.preventDefault(); void mutate(async () => {
        await runSharedCreation(projectId, 'assistance', message, operationId => postAssistance(projectId, message, operationId)); setMessage('');
      }, 'Assistance message posted.'); }}>
        <label>Assistance message <textarea required maxLength={2000} value={message} onChange={e => setMessage(e.target.value)} /></label>
        <button className="button button--secondary" disabled={busy || !message.trim()}>Post message</button>
      </form>
      <h3>Shared workflow</h3>
      {workflows.length === 0 ? <p>No workflow items yet.</p> : <ul>{workflows.map(w =>
        <li key={w.id}><p>{w.title} · {w.state.replace('_', ' ')}</p>
          {sharing.role !== 'VIEWER' && w.state !== 'DONE' && <>
            {w.state === 'OPEN' && <button type="button" disabled={busy} onClick={() => void mutate(
              () => transitionWorkflow(projectId, w, 'IN_PROGRESS'), 'Workflow updated.')}>Start {w.title}</button>}
            {w.state === 'IN_PROGRESS' && <>
              <button type="button" disabled={busy} onClick={() => void mutate(
                () => transitionWorkflow(projectId, w, 'DONE'), 'Workflow updated.')}>Complete {w.title}</button>
              <button type="button" disabled={busy} onClick={() => void mutate(
                () => transitionWorkflow(projectId, w, 'OPEN'), 'Workflow updated.')}>Reopen {w.title}</button>
            </>}
          </>}
        </li>)}</ul>}
      {sharing.role !== 'VIEWER' && <form onSubmit={e => { e.preventDefault(); void mutate(async () => {
        await runSharedCreation(projectId, 'workflow', title, operationId => createWorkflow(projectId, title, operationId)); setTitle('');
      }, 'Workflow item created.'); }}>
        <label>Workflow item title <input required maxLength={120} value={title} onChange={e => setTitle(e.target.value)} /></label>
        <button className="button button--secondary" disabled={busy || !title.trim()}>Create workflow item</button>
      </form>}
      <button className="button button--quiet" type="button" disabled={busy} onClick={reload}>Refresh collaboration</button>
    </>}
  </section>;
}
