import { useEffect, useRef, useState } from 'react';
import { AuthApiError } from '../../api/authClient';
import { getBrickRevisionHistory, type BrickRevisionHistory } from '../../api/brickClient';
import { brickRevisionSelectionHash } from '../../projects/listingFeature';

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}

export default function BrickRevisionHistoryPanel({ projectId }: { projectId: string }) {
  const [history, setHistory] = useState<BrickRevisionHistory | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<AuthApiError | null>(null);
  const [retry, setRetry] = useState(0);
  const request = useRef<{ key: string; promise: Promise<BrickRevisionHistory> } | null>(null);

  useEffect(() => {
    let disposed = false;
    setLoading(true);
    setHistory(null);
    setError(null);
    const key = `${projectId}/${retry}`;
    if (!request.current || request.current.key !== key) {
      request.current = { key, promise: getBrickRevisionHistory(projectId) };
    }
    request.current.promise
      .then((result) => { if (!disposed) setHistory(result); })
      .catch((reason: unknown) => {
        if (disposed || (reason instanceof DOMException && reason.name === 'AbortError')) return;
        setError(reason instanceof AuthApiError ? reason : new AuthApiError(0, 'Brick revision history is unavailable.'));
      })
      .finally(() => { if (!disposed) setLoading(false); });
    return () => { disposed = true; };
  }, [projectId, retry]);

  return <section className="project-detail" aria-labelledby="brick-history-heading">
    <a className="button button--quiet project-detail-back" href={`#/projects/${projectId}?mode=live`}>← Back to Brick project</a>
    <div className="project-detail-heading">
      <p className="eyebrow">Brick Studio</p>
      <h1 id="brick-history-heading">Revision history</h1>
    </div>
    {loading && <p role="status" aria-live="polite">Loading Brick revision history…</p>}
    {!loading && error?.status === 401 && <div className="empty-state" role="alert">
      <h2>Your session expired</h2><p>Sign in again to view this Brick project's history.</p>
      <a className="button button--primary" href="#/auth">Sign in again</a>
    </div>}
    {!loading && error?.status === 404 && <div className="empty-state" role="alert">
      <h2>Brick project unavailable</h2><p>This project history is unavailable or could not be found.</p>
    </div>}
    {!loading && error && error.status !== 401 && error.status !== 404 && <div className="empty-state" role="alert">
      <h2>Brick revision history unavailable</h2><p>The request failed. Try again shortly.</p>
      <button className="button button--secondary" type="button" onClick={() => setRetry((value) => value + 1)}>Retry</button>
    </div>}
    {!loading && !error && history?.revisions.length === 0 && <div className="empty-state">
      <h2>No retained revisions</h2><p>This Brick project has no retained revision metadata.</p>
    </div>}
    {!loading && !error && history && history.revisions.length > 0 && <ol className="brick-revision-list" aria-label="Brick revisions">
      {history.revisions.map((revision) => <li key={revision.revisionId} className="brick-revision-item">
        <article aria-labelledby={`brick-revision-${revision.version}`}>
          <div className="brick-revision-title">
            <h2 id={`brick-revision-${revision.version}`}>Revision {revision.version}</h2>
            {revision.current && <span className="brick-revision-current">Current revision</span>}
          </div>
          <dl className="project-detail-fields">
            <div><dt>Revision ID</dt><dd><code>{revision.revisionId}</code></dd></div>
            <div><dt>Created</dt><dd><time dateTime={revision.createdAt}>{formatDate(revision.createdAt)}</time></dd></div>
            <div><dt>Catalogue release</dt><dd>{revision.catalogueReleaseId} · v{revision.catalogueVersion}</dd></div>
            <div><dt>Catalogue digest</dt><dd><code>{revision.catalogueDigest}</code></dd></div>
          </dl>
          <a className="button button--secondary" href={brickRevisionSelectionHash({
            projectId, version: revision.version, revisionId: revision.revisionId,
          })}>View revision {revision.version}</a>
        </article>
      </li>)}
    </ol>}
  </section>;
}
