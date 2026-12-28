import { useEffect, useRef, useState } from 'react';
import { AuthApiError } from '../api/authClient';
import { getProjectDetail, renameProject, type ProjectDetail, type ProjectStudio } from '../api/projectListingClient';
import SharedProjectPanel from './SharedProjectPanel';
import type { SharedRole } from '../api/sharedClient';

const studioLabels: Record<ProjectStudio, string> = {
  PAPER: 'Paper Studio', BOOK: 'Book Studio', BRICK: 'Brick Studio',
};

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}

export default function ProjectDetailPanel({ projectId }: { projectId: string }) {
  const [detail, setDetail] = useState<ProjectDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<AuthApiError | null>(null);
  const [retry, setRetry] = useState(0);
  const [editingName, setEditingName] = useState(false);
  const [nameDraft, setNameDraft] = useState('');
  const [savingName, setSavingName] = useState(false);
  const [renameError, setRenameError] = useState<AuthApiError | null>(null);
  const [renameMessage, setRenameMessage] = useState('');
  const [sharedRole, setSharedRole] = useState<SharedRole | null>(null);
  const nameInput = useRef<HTMLInputElement>(null);
  const renameButton = useRef<HTMLButtonElement>(null);
  const restoreRenameFocus = useRef(false);

  useEffect(() => {
    if (editingName) {
      nameInput.current?.focus();
    } else if (restoreRenameFocus.current && !loading && detail) {
      renameButton.current?.focus();
      restoreRenameFocus.current = false;
    }
  }, [editingName, loading, detail]);

  useEffect(() => {
    const controller = new AbortController();
    let disposed = false;
    setLoading(true);
    setDetail(null);
    setError(null);
    getProjectDetail(projectId, controller.signal)
      .then((result) => { if (!disposed) { setDetail(result); setNameDraft(result.name); } })
      .catch((reason: unknown) => {
        if (disposed || (reason instanceof DOMException && reason.name === 'AbortError')) return;
        setError(reason instanceof AuthApiError ? reason : new AuthApiError(0, 'Project details could not be loaded.'));
      })
      .finally(() => { if (!disposed) setLoading(false); });
    return () => { disposed = true; controller.abort(); };
  }, [projectId, retry]);

  async function submitRename(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!detail || savingName) return;
    setSavingName(true);
    setRenameError(null);
    setRenameMessage('');
    try {
      const renamed = await renameProject(projectId, detail.metadataVersion, nameDraft.trim().normalize('NFC'));
      setDetail({ ...detail, name: renamed.name, metadataVersion: renamed.metadataVersion, updatedAt: renamed.updatedAt });
      setNameDraft(renamed.name);
      restoreRenameFocus.current = true;
      setEditingName(false);
      setRenameMessage('Project name updated. No design revision was created.');
    } catch (reason) {
      setRenameError(reason instanceof AuthApiError ? reason : new AuthApiError(0, 'The project name could not be updated.'));
    } finally { setSavingName(false); }
  }

  return <section className="project-detail" aria-labelledby="project-detail-heading">
    <a className="button button--quiet project-detail-back" href="#/projects?mode=live">← Back to saved projects</a>
    <div className="project-detail-heading">
      <p className="eyebrow">Project details</p>
      <h1 id="project-detail-heading">{loading ? 'Loading project…' : detail?.name ?? 'Project unavailable'}</h1>
    </div>
    {loading && <p role="status" aria-live="polite">Loading project details…</p>}
    {!loading && error?.status === 401 && <div className="empty-state" role="alert">
      <h2>Your session expired</h2><p>Sign in again to view this project.</p><a className="button button--primary" href="#/auth">Sign in again</a>
    </div>}
    {!loading && error?.status === 404 && <div className="empty-state" role="alert">
      <h2>Project not found</h2><p>This project is unavailable or could not be found.</p>
    </div>}
    {!loading && error && error.status !== 401 && error.status !== 404 && <div className="empty-state" role="alert">
      <h2>Project details could not be loaded</h2><p>The request failed. Try again shortly.</p>
      <button className="button button--secondary" type="button" onClick={() => setRetry((value) => value + 1)}>Retry</button>
    </div>}
    {!loading && !error && detail && <>
      <dl className="project-detail-fields">
        <div><dt>Studio</dt><dd>{studioLabels[detail.studio]}</dd></div>
        <div><dt>Created</dt><dd><time dateTime={detail.createdAt}>{formatDate(detail.createdAt)}</time></dd></div>
        <div><dt>Last edited</dt><dd><time dateTime={detail.updatedAt}>{formatDate(detail.updatedAt)}</time></dd></div>
        <div><dt>Project state</dt><dd>{detail.lifecycleState === 'NOT_STARTED' ? 'Project shell · not started' : 'Has a saved revision'}</dd></div>
      </dl>
      {sharedRole === 'OWNER' && (!editingName ? <button ref={renameButton} className="button button--secondary" type="button" onClick={() => {
        setNameDraft(detail.name); setRenameError(null); setRenameMessage(''); setEditingName(true);
      }}>Rename project</button> : <form className="project-rename-form" onSubmit={submitRename}>
        <label className="filter-control" htmlFor="project-rename-name">Project name
          <input ref={nameInput} id="project-rename-name" value={nameDraft} maxLength={120} required autoComplete="off"
            aria-invalid={Boolean(renameError?.fieldErrors['/name'])}
            aria-describedby={renameError?.fieldErrors['/name'] ? 'project-rename-name-error' : undefined}
            onChange={(event) => setNameDraft(event.target.value)} />
        </label>
        {renameError?.fieldErrors['/name'] && <p id="project-rename-name-error" role="alert">Enter a project name of 1 to 120 characters.</p>}
        {renameError && !renameError.fieldErrors['/name'] && <div role="alert" className="project-rename-error">
          {renameError.status === 401 ? <><p>Your session expired. Sign in again to rename this project.</p><a href="#/auth">Sign in</a></>
            : renameError.status === 409 ? <><p>This project changed since it was loaded. Reload its details before retrying.</p>
              <button className="button button--secondary" type="button" onClick={() => {
                setEditingName(false); setRetry((value) => value + 1);
              }}>Reload project</button></>
              : <p>The project name could not be updated. Try again shortly.</p>}
        </div>}
        {renameMessage && <p role="status" aria-live="polite">{renameMessage}</p>}
        {savingName && <p role="status" aria-live="polite">Updating project name…</p>}
        <div className="project-rename-actions">
          <button className="button button--primary" type="submit" disabled={savingName || !nameDraft.trim()}>
            {savingName ? 'Saving…' : 'Save name'}
          </button>
          <button className="button button--secondary" type="button" disabled={savingName}
            onClick={() => { restoreRenameFocus.current = true; setEditingName(false); setRenameError(null); }}>Cancel</button>
        </div>
      </form>)}
      {!editingName && renameMessage && <p role="status" aria-live="polite">{renameMessage}</p>}
      {!editingName && renameError?.status === 401 && <div role="alert"><p>Your session expired. Sign in again.</p><a href="#/auth">Sign in</a></div>}
      {detail.studio === 'BRICK' && <a className="button button--secondary brick-history-link"
        href={`#/brick/projects/${projectId}/revisions?mode=live`}>View Brick revision history</a>}
      {detail.studio === 'PAPER' && <a className="button button--secondary"
        href={`#/paper-calculation?projectId=${projectId}`}>Open Paper Studio</a>}
      <SharedProjectPanel key={projectId} projectId={projectId} onRole={setSharedRole} />
    </>}
  </section>;
}
