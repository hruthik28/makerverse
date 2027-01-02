import { useState } from 'react';
import type { ReactNode } from 'react';

type Revision = { current: boolean; currentVersion: number; revisionVersion: number };

/** Read only, bounded reconciliation. The caller supplies an owner-scoped read. */
export async function readCurrentRevision<T extends Revision>(read: (version: number) => Promise<T>, start: number): Promise<T> {
  if (!Number.isSafeInteger(start) || start < 1) throw new Error('Invalid revision.');
  let version = start;
  for (let attempt = 0; attempt < 3; attempt++) {
    const revision = await read(version);
    if (revision.revisionVersion !== version || !Number.isSafeInteger(revision.currentVersion)
        || revision.currentVersion < version || revision.current !== (revision.currentVersion === version)) {
      throw new Error('The selected revision could not be verified.');
    }
    if (revision.current && revision.revisionVersion === revision.currentVersion) return revision;
    if (!Number.isSafeInteger(revision.currentVersion) || revision.currentVersion <= version) break;
    version = revision.currentVersion;
  }
  throw new Error('The project changed again. Try reviewing the latest revision.');
}

export function RevisionRecovery<T extends Revision>({ inspect, replace, disabled, describe }: {
  inspect: () => Promise<T>; replace: (revision: T) => void; disabled: boolean;
  describe: (revision: T) => ReactNode;
}) {
  const [revision, setRevision] = useState<T | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  async function review() {
    setLoading(true); setError(''); setRevision(null);
    try { setRevision(await inspect()); }
    catch { setError('The latest revision could not be reviewed. Your draft is still here.'); }
    finally { setLoading(false); }
  }
  return <section className="studio-templates" aria-label="Revision conflict recovery">
    <h2>Project changed</h2><p>Your draft is still open. Review the latest saved revision before deciding whether to replace it.</p>
    <button type="button" disabled={disabled || loading} onClick={() => void review()}>Review latest revision</button>
    {error && <p role="alert">{error}</p>}
    {revision && <div className="studio-template-confirm"><p role="status">Latest saved revision {revision.revisionVersion}.</p>
      <div aria-label="Saved revision details">{describe(revision)}</div>
      <p>Replacing the workspace discards the current unsaved draft.</p>
      <button type="button" disabled={disabled || loading} onClick={() => replace(revision)}>Replace draft with saved revision</button>
      <button type="button" disabled={disabled || loading} onClick={() => setRevision(null)}>Keep draft</button></div>}
  </section>;
}
