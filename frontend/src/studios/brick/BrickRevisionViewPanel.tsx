import { useEffect, useRef, useState } from 'react';
import { AuthApiError } from '../../api/authClient';
import { exportSavedBrickRevision, reopenBrickRevision, type BrickSavedConfiguration } from '../../api/brickClient';

export default function BrickRevisionViewPanel({ projectId, version, revisionId }: {
  projectId: string; version: number; revisionId: string;
}) {
  const [loaded, setLoaded] = useState<BrickSavedConfiguration | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<AuthApiError | null>(null);
  const [retry, setRetry] = useState(0);
  const [exporting, setExporting] = useState<'csv' | 'pdf' | null>(null);
  const [exportError, setExportError] = useState<AuthApiError | null>(null);
  const request = useRef<{ key: string; promise: Promise<BrickSavedConfiguration> } | null>(null);

  useEffect(() => {
    let disposed = false;
    setLoading(true);
    setLoaded(null);
    setError(null);
    const key = `${projectId}/${version}/${revisionId}/${retry}`;
    if (!request.current || request.current.key !== key) {
      request.current = { key, promise: reopenBrickRevision(projectId, version, revisionId) };
    }
    request.current.promise.then((saved) => {
      if (saved.current !== (saved.revisionVersion === saved.currentVersion)
        || saved.configuration.catalogueRelease !== saved.calculation.catalogueRelease) {
        throw new AuthApiError(502, 'The selected Brick revision could not be verified.');
      }
      if (!disposed) setLoaded(saved);
    }).catch((reason: unknown) => {
      if (disposed || (reason instanceof DOMException && reason.name === 'AbortError')) return;
      setError(reason instanceof AuthApiError ? reason : new AuthApiError(0, 'The selected Brick revision is unavailable.'));
    }).finally(() => { if (!disposed) setLoading(false); });
    return () => { disposed = true; };
  }, [projectId, version, revisionId, retry]);

  const historyHref = `#/brick/projects/${projectId}/revisions?mode=live`;
  async function download(format: 'csv' | 'pdf') {
    if (!loaded?.current || exporting) return;
    setExporting(format); setExportError(null);
    try {
      const artifact = await exportSavedBrickRevision(projectId, revisionId, format);
      const url = URL.createObjectURL(artifact);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = `makerverse-brick-${projectId}-r${loaded.revisionVersion}.${format}`;
      anchor.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (reason) {
      setExportError(reason instanceof AuthApiError ? reason : new AuthApiError(0, 'The Brick export failed.'));
    } finally { setExporting(null); }
  }
  return <section className="project-detail" aria-labelledby="brick-revision-view-heading">
    <div className="project-detail-actions">
      <a className="button button--quiet project-detail-back" href={historyHref}>← Back to revision history</a>
      <a className="button button--quiet" href={`#/projects/${projectId}?mode=live`}>Brick project details</a>
    </div>
    <div className="project-detail-heading">
      <p className="eyebrow">Brick Studio · Read only</p>
      <h1 id="brick-revision-view-heading">Revision {version}</h1>
      <p className="lede">Viewing this retained revision does not restore or change the project.</p>
    </div>
    {loading && <p role="status" aria-live="polite">Loading selected Brick revision…</p>}
    {!loading && error?.status === 401 && <div className="empty-state" role="alert">
      <h2>Your session expired</h2><p>Sign in again to view this Brick revision.</p>
      <a className="button button--primary" href="#/auth">Sign in again</a>
    </div>}
    {!loading && error?.status === 404 && <div className="empty-state" role="alert">
      <h2>Brick revision unavailable</h2><p>This selected revision is unavailable or could not be found.</p>
    </div>}
    {!loading && error && error.status !== 401 && error.status !== 404 && <div className="empty-state" role="alert">
      <h2>Brick revision could not be verified</h2><p>The request failed. Try again shortly.</p>
      <button className="button button--secondary" type="button" onClick={() => setRetry((value) => value + 1)}>Retry</button>
    </div>}
    {!loading && !error && loaded && <>
      <p className="brick-revision-current">{loaded.current ? 'Current revision' : 'Historical revision'} · Read-only view</p>
      <dl className="project-detail-fields">
        <div><dt>Revision ID</dt><dd><code>{loaded.revisionId}</code></dd></div>
        <div><dt>Created</dt><dd><time dateTime={loaded.createdAt}>{new Intl.DateTimeFormat(undefined,
          { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(loaded.createdAt))}</time></dd></div>
        <div><dt>Catalogue release</dt><dd>{loaded.configuration.catalogueRelease} · v{loaded.configuration.catalogueVersion}</dd></div>
        <div><dt>Catalogue digest</dt><dd><code>{loaded.catalogueDigest}</code></dd></div>
      </dl>
      {loaded.current && __MAKERVERSE_DISPOSABLE_BRICK_EXPORT_UI_ENABLED__ && <section aria-labelledby="brick-saved-export-heading">
        <h2 id="brick-saved-export-heading">Export current saved revision</h2>
        <p>Downloads are generated from this exact verified revision and do not change the project.</p>
        <div className="project-detail-actions">
          <button className="button button--secondary" type="button" disabled={exporting !== null}
            onClick={() => void download('csv')}>{exporting === 'csv' ? 'Preparing CSV…' : 'Download saved revision CSV'}</button>
          <button className="button button--secondary" type="button" disabled={exporting !== null}
            onClick={() => void download('pdf')}>{exporting === 'pdf' ? 'Preparing PDF…' : 'Download saved revision PDF'}</button>
        </div>
        {exporting && <p role="status" aria-live="polite">Preparing the complete saved-revision export…</p>}
        {exportError?.status === 401 && <div role="alert"><p>Your session expired. Sign in again to export.</p><a href="#/auth">Sign in again</a></div>}
        {exportError?.status === 404 && <p role="alert">The saved revision is unavailable.</p>}
        {exportError?.status === 409 && <div role="alert"><p>The project changed. Reload revision history and select its current revision.</p>
          <a href={historyHref}>Reload revision history</a></div>}
        {exportError && ![401, 404, 409].includes(exportError.status) && <p role="alert">The export could not be prepared. Try again shortly.</p>}
      </section>}
      <section className="brick-revision-design" aria-labelledby="brick-revision-design-heading">
        <h2 id="brick-revision-design-heading">Saved Brick design</h2>
        <p>{loaded.configuration.placements.length} placements · {loaded.calculation.stages.length} digital presentation stages</p>
        <ol aria-label="Saved placements">
          {loaded.configuration.placements.map((placement) => <li key={placement.placementId}>
            {placement.partCode} · {placement.color} at X {placement.x}, Y {placement.y}, Z {placement.z}, rotation {placement.rotationCode}°
          </li>)}
        </ol>
        <p>Stages are a digital presentation sequence and are not physically validated assembly instructions.</p>
      </section>
    </>}
  </section>;
}
