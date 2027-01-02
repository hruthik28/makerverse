import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { AuthApiError } from '../../api/authClient';
import type { AuthUser } from '../../api/authClient';
import { calculateBook, createSavedBook, exportBook, getBookRevisionHistory, reopenBook, saveBookRevision } from '../../api/bookClient';
import type { BookCalculation, BookCalculationInput, BookExportFormat, BookRevisionHistory, SavedBook } from '../../api/bookClient';
import { listProjects } from '../../api/projectListingClient';
import type { ProjectSummary } from '../../api/projectListingClient';
import { BookPageWorkspace } from './BookPageWorkspace';
import { StudioHeader } from '../StudioHeader';
import { StudioTemplates } from '../StudioTemplates';
import { readCurrentRevision, RevisionRecovery } from '../RevisionRecovery';
import { useAppSession } from '../../auth/AppSession';
import './book-calculation.css';

const pageCounts = Array.from({ length: 15 }, (_, index) => String(8 + index * 4));
const exportExtension: Record<BookExportFormat, string> = { PDF: 'pdf', SVG: 'zip', CSV: 'csv' };
type DimensionField = 'trimWidthMm' | 'trimHeightMm' | 'sheetWidthMm' | 'sheetHeightMm';
type MarginField = 'topMm' | 'rightMm' | 'bottomMm' | 'leftMm';

const demos: Record<'A5' | 'A6', BookCalculationInput> = {
  A5: { bindingType: 'SADDLE_STITCH', printedPageCount: 24, signatureCapacity: 24,
    trimWidthMm: '148', trimHeightMm: '210', sheetWidthMm: '320', sheetHeightMm: '230',
    stockThicknessMm: '0.10', margins: { topMm: '5', rightMm: '5', bottomMm: '5', leftMm: '5' } },
  A6: { bindingType: 'PAMPHLET_STITCH', printedPageCount: 32, signatureCapacity: 16,
    trimWidthMm: '105', trimHeightMm: '148', sheetWidthMm: '230', sheetHeightMm: '170',
    stockThicknessMm: '0.12', margins: { topMm: '5', rightMm: '5', bottomMm: '5', leftMm: '5' } },
};

const bookTemplates = [
  { id: 'A5', revision: 1, label: 'A5 saddle notebook', aliases: ['a5', 'saddle notebook'], inputs: '24 pages · saddle stitch · 148 × 210 mm trim · 320 × 230 mm sheet · 0.10 mm stock · 5 mm margins' },
  { id: 'A6', revision: 1, label: 'A6 sewn booklet', aliases: ['a6', 'sewn booklet'], inputs: '32 pages · pamphlet stitch · 105 × 148 mm trim · 230 × 170 mm sheet · 0.12 mm stock · 5 mm margins' },
] as const;

type PendingBookSave = { projectId: string | null; expectedVersion: number; identity: string; deadline: string; input: BookCalculationInput };

function mutationDeadline() {
  return new Date(Date.now() + 120_000).toISOString().replace(/\.(\d{3})Z$/, (_, milliseconds: string) => `.${milliseconds}000Z`);
}

export default function BookCalculationPage() {
  const { user: appUser, status: appStatus } = useAppSession();
  const [user, setUser] = useState<AuthUser | null>(null);
  const [sessionState, setSessionState] = useState<'checking' | 'signed-out' | 'ready' | 'unavailable'>('checking');
  const [input, setInput] = useState(demos.A5);
  const [result, setResult] = useState<BookCalculation | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Readonly<Record<string, string>>>({});
  const [saved, setSaved] = useState<SavedBook | null>(null);
  const [history, setHistory] = useState<BookRevisionHistory | null>(null);
  const [savedInputKey, setSavedInputKey] = useState('');
  const [projectId, setProjectId] = useState('');
  const [revision, setRevision] = useState('1');
  const [notice, setNotice] = useState('');
  const [saveUnknown, setSaveUnknown] = useState(false);
  const [conflict, setConflict] = useState(false);
  const pendingSave = useRef<PendingBookSave | null>(null);
  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [projectCursor, setProjectCursor] = useState<string | null>(null);
  const [listLoaded, setListLoaded] = useState(false);
  const [pageOrder, setPageOrder] = useState<number[]>([]);
  const [format, setFormat] = useState<'A5' | 'A6' | 'CUSTOM'>('A5');
  const [autoCalculate, setAutoCalculate] = useState(true);
  const requestNumber = useRef(0);
  const lastRequested = useRef('');

  useEffect(() => {
    setUser(appUser);
    setSessionState(appStatus === 'checking' ? 'checking' : appStatus === 'unavailable' ? 'unavailable' : appUser ? 'ready' : 'signed-out');
  }, [appUser, appStatus]);

  useEffect(() => {
    const count = input.printedPageCount;
    const valid = input.pageOrder?.length === count && new Set(input.pageOrder).size === count
      && input.pageOrder.every(n => n >= 1 && n <= count);
    const order = valid ? input.pageOrder! : Array.from({ length: count }, (_, i) => i + 1);
    setPageOrder(order);
    if (input.pageOrder && !valid) setInput(previous => ({ ...previous, pageOrder: undefined }));
  }, [input.printedPageCount, input.pageOrder]);

  function update<K extends keyof BookCalculationInput>(key: K, value: BookCalculationInput[K]) {
    requestNumber.current++;
    setBusy(false);
    setInput((current) => ({ ...current, [key]: value }));
    setResult(null); setError(''); setFieldErrors({});
  }

  function updateDimension(key: DimensionField, value: string) {
    requestNumber.current++;
    setBusy(false);
    setInput((current) => ({ ...current, [key]: value }));
    if (key === 'trimWidthMm' || key === 'trimHeightMm') setFormat('CUSTOM');
    setResult(null); setError(''); setFieldErrors({});
  }

  function updateMargin(key: MarginField, value: string) {
    requestNumber.current++;
    setBusy(false);
    setInput((current) => ({ ...current, margins: { ...current.margins, [key]: value } }));
    setResult(null); setError(''); setFieldErrors({});
  }

  async function runCalculation() {
    const number = ++requestNumber.current;
    lastRequested.current = JSON.stringify(input);
    setBusy(true); setError(''); setFieldErrors({}); setResult(null);
    try {
      const next = await calculateBook(input);
      if (number === requestNumber.current) setResult(next);
    } catch (reason) {
      if (number !== requestNumber.current) return;
      if (reason instanceof AuthApiError && reason.status === 401) {
        setUser(null); setSessionState('signed-out');
        setError('Your session expired. Sign in again to calculate this Book.');
      } else if (reason instanceof AuthApiError) {
        setError(reason.message); setFieldErrors(reason.fieldErrors);
      } else setError('The calculation could not be completed. Try again shortly.');
    } finally { if (number === requestNumber.current) setBusy(false); }
  }

  useEffect(() => {
    if (!autoCalculate || !user || JSON.stringify(input) === lastRequested.current) return;
    const timer = window.setTimeout(() => { void runCalculation(); }, 500);
    return () => window.clearTimeout(timer);
  // Each edit captures the current input. In-flight requests are invalidated on edit.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [input, autoCalculate, user]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!user) return;
    setAutoCalculate(true);
    await runCalculation();
  }

  function loadDemo(format: 'A5' | 'A6') {
    setConflict(false);
    requestNumber.current++;
    setInput(demos[format]); setResult(null); setError(''); setFieldErrors({});
    setAutoCalculate(true);
    setFormat(format);
    setSaved(null); setNotice(`${format} demonstration loaded. Calculate to inspect the layout.`);
    setSavedInputKey(''); setSaveUnknown(false);
    setBusy(false);
  }

  function selectFormat(value: 'A5' | 'A6' | 'CUSTOM') {
    setFormat(value);
    if (value === 'CUSTOM') return;
    requestNumber.current++;
    setBusy(false); setResult(null); setError(''); setFieldErrors({});
    setInput((current) => ({ ...current, trimWidthMm: value === 'A5' ? '148' : '105',
      trimHeightMm: value === 'A5' ? '210' : '148' }));
  }

  async function saveProject(retry = false) {
    if (busy || (!retry && (!result || saveUnknown || (saved && !saved.current && !canRestore)))) return;
    const operation = retry ? pendingSave.current : {
      projectId: saved?.projectId ?? null, expectedVersion: saved?.currentVersion ?? 0,
      identity: crypto.randomUUID(), deadline: mutationDeadline(), input,
    };
    if (!operation) return;
    pendingSave.current = operation;
    setBusy(true); setError(''); setNotice('');
    try {
      const next = operation.projectId
        ? await saveBookRevision(operation.projectId, operation.expectedVersion, operation.input, operation.identity, operation.deadline)
        : await createSavedBook(operation.input, operation.identity, operation.deadline);
      setSaved(next); setHistory(null); setProjectId(next.projectId); setRevision(String(next.revisionVersion));
      setSavedInputKey(JSON.stringify(operation.input));
      setSaveUnknown(false); pendingSave.current = null;
      setNotice(`Saved ${next.name}, revision ${next.revisionVersion}. Project ID: ${next.projectId}`);
    } catch (reason) {
      if (reason instanceof AuthApiError && (reason.code === 'MUTATION_INTENT_CLOSED' || reason.code === 'MUTATION_WINDOW_CLOSED')) {
        pendingSave.current = null;
        setSaveUnknown(false);
        setError('The save closed without committing. You can start a new save.');
      } else if (retry) {
        setSaveUnknown(true);
        setError('The save outcome remains unknown. Check the same save again or reopen the project.');
      } else if (reason instanceof AuthApiError && reason.status === 409) {
        pendingSave.current = null;
        setConflict(Boolean(saved));
        setError('The project changed. Reopen the current revision before saving.');
        setSaveUnknown(true);
      } else if (reason instanceof AuthApiError && reason.status >= 400 && reason.status < 500) {
        pendingSave.current = null;
        setError(reason.message);
      } else {
        setSaveUnknown(true);
        if (saved) { setProjectId(saved.projectId); setRevision(String(saved.currentVersion + 1)); }
        setError('Save outcome unknown. Check the project list and reopen the current revision before saving again.');
      }
    } finally { setBusy(false); }
  }

  async function openProject(id = projectId.trim(), version = Number(revision)) {
    setBusy(true); setError(''); setNotice('');
    try {
      const next = await reopenBook(id, version);
      applyOpenedBook(next);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Could not reopen the project.'); }
    finally { setBusy(false); }
  }

  function applyOpenedBook(next: SavedBook) {
      requestNumber.current++;
      setSaved(next); setInput(next.configuration); setResult(next.calculation);
      setHistory(previous => previous?.projectId === next.projectId ? previous : null);
      setSaveUnknown(false);
      setConflict(false); setError('');
      setProjectId(next.projectId); setRevision(String(next.revisionVersion));
      pendingSave.current = null;
      setFormat(next.configuration.trimWidthMm === '148' && next.configuration.trimHeightMm === '210' ? 'A5'
        : next.configuration.trimWidthMm === '105' && next.configuration.trimHeightMm === '148' ? 'A6' : 'CUSTOM');
      setSavedInputKey(JSON.stringify(next.configuration));
      lastRequested.current = JSON.stringify(next.configuration);
      setAutoCalculate(true);
      setNotice(`Opened revision ${next.revisionVersion}.`);
  }

  async function loadHistory() {
    if (!saved) return;
    setError('');
    try { setHistory(await getBookRevisionHistory(saved.projectId)); }
    catch { setError('Book revision history could not be loaded.'); }
  }

  async function loadProjects(more = false) {
    setError('');
    try {
      const page = await listProjects({ query: '', studio: 'BOOK', sort: 'updatedAt', direction: 'desc',
        limit: 20, cursor: more ? projectCursor : null });
      setProjects((previous) => more ? [...previous, ...page.items] : page.items);
      setProjectCursor(page.nextCursor); setListLoaded(true);
    } catch { setError('The Book project list could not be loaded.'); }
  }

  async function download(format: BookExportFormat) {
    if (!saved || !saved.current) return;
    setBusy(true); setError(''); setNotice('');
    try {
      const blob = await exportBook(saved, format);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `book-${saved.projectId}-r${saved.revisionVersion}.${exportExtension[format]}`;
      link.click(); window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setNotice('Export downloaded.');
    } catch { setError('Export could not be completed. Check that the saved revision is current and fits the sheet.'); }
    finally { setBusy(false); }
  }

  const matchesSavedRevision = savedInputKey === JSON.stringify(input);
  const isHistoricalRevision = Boolean(saved && !saved.current);
  const canRestore = isHistoricalRevision && matchesSavedRevision;
  const canExport = Boolean(saved?.current && result && matchesSavedRevision && !busy);

  return <div className="book-calc-page maker-studio maker-studio--book">
    <a className="skip-link" href="#book-calc-main">Skip to main content</a>
    <StudioHeader studio="Book" />
    <main id="book-calc-main" className="book-calc-main maker-studio-main" tabIndex={-1}>
      <div className="studio-intro"><h1>Book calculation</h1>
        <p>Arrange pages into folded sheets for printing. Choose a preset, reorder pages, then calculate the front and back sheet layout.</p></div>
      {sessionState === 'checking' && <p role="status">Checking your account…</p>}
      {sessionState === 'unavailable' && <p className="book-calc-message" role="alert">Account status is unavailable. Refresh after the local service is running.</p>}
      {sessionState === 'signed-out' && appStatus === 'guest' && <section className="book-calc-card"><h2>Guest session</h2><p>Book calculations currently require an account. Your guest browsing session remains active across the workshop.</p><a href="#/projects">Back to studios</a></section>}
      {sessionState === 'signed-out' && appStatus !== 'guest' && <section className="book-calc-card book-calc-gate" aria-labelledby="book-auth-title">
        <h2 id="book-auth-title">Sign in to calculate a Book</h2><p>This calculation is available only to an authenticated account.</p>
        {error && <p role="alert">{error}</p>}<a className="book-calc-button" href="#/auth">Sign in</a>
      </section>}
      {sessionState === 'ready' && user && <>
        <p className="book-calc-account">Signed in as <strong>{user.email}</strong> · <a href="#/auth">Account settings</a></p>
        <StudioTemplates templates={bookTemplates} onApply={loadDemo} disabled={busy || saveUnknown} />
        {conflict && saved && <RevisionRecovery disabled={busy}
          inspect={async () => {
            // Old revisions may have been pruned while this draft was open.
            const latest = await getBookRevisionHistory(saved.projectId);
            return readCurrentRevision(version => reopenBook(saved.projectId, version), latest.currentVersion);
          }}
          describe={revision => <p>{revision.configuration.bindingType === 'SADDLE_STITCH' ? 'Saddle stitch' : 'Pamphlet stitch'}
            {' · '}{revision.configuration.printedPageCount} pages · {revision.configuration.trimWidthMm} × {revision.configuration.trimHeightMm} mm trim</p>}
          replace={applyOpenedBook} />}
        <section className="book-calc-card book-calc-actions" aria-label="Book demonstrations">
          <h2>Start with a demonstration</h2>
          <div className="book-calc-action-row">
            <button type="button" onClick={() => loadDemo('A5')} disabled={busy || saveUnknown}>A5 saddle notebook</button>
            <button type="button" onClick={() => loadDemo('A6')} disabled={busy || saveUnknown}>A6 sewn booklet</button>
          </div>
        </section>
        <div className="studio-layout">
        <div className="studio-stage book-stage">
          {input.printedPageCount > 0 ? <BookPageWorkspace key={input.printedPageCount} count={input.printedPageCount}
            order={pageOrder} onOrder={order => { setPageOrder(order); update('pageOrder', order); }}
            onCount={count => {
              const order = [...pageOrder.filter(id => id <= count),
                ...Array.from({ length: Math.max(0, count - input.printedPageCount) }, (_, i) => input.printedPageCount + i + 1)];
              requestNumber.current++; setBusy(false); setResult(null); setError(''); setFieldErrors({});
              setPageOrder(order); setInput(current => ({ ...current, printedPageCount: count, pageOrder: order }));
            }} result={result} />
            : <section className="studio-empty"><h2>Document workspace</h2><p>Choose a page count in Book setup to arrange the pages and preview the imposed sheets.</p></section>}
          {result && <BookResults result={result} />}
        </div>
        <aside className="studio-inspector" aria-label="Book controls">
        <form className="book-calc-card book-calc-form" onSubmit={(event) => void submit(event)}>
          <fieldset><legend>Book setup</legend>
            <label>Binding<select aria-label="Binding" value={input.bindingType} onChange={(event) => update('bindingType', event.target.value)} required>
              <option value="">Choose a binding</option><option value="SADDLE_STITCH">Saddle stitch</option><option value="PAMPHLET_STITCH">Pamphlet stitch</option>
            </select></label>
            <label>Printed pages<select aria-label="Printed pages" value={input.printedPageCount || ''} onChange={(event) => update('printedPageCount', Number(event.target.value))} required>
              <option value="">Choose a page count</option>{pageCounts.map((count) => <option key={count} value={count}>{count}</option>)}
            </select></label>
            <label>Signature capacity<select aria-label="Signature capacity" value={input.signatureCapacity || ''} onChange={(event) => update('signatureCapacity', Number(event.target.value))} required>
              <option value="">Choose a capacity</option>{pageCounts.map((count) => <option key={count} value={count}>{count}</option>)}
            </select></label>
          </fieldset>
          <fieldset><legend>Direct dimensions · mm</legend>
          <label>Trim format<select value={format} onChange={(event) => selectFormat(event.target.value as 'A5' | 'A6' | 'CUSTOM')}>
            <option value="CUSTOM">Custom dimensions</option><option value="A5">A5 · 148 × 210 mm</option><option value="A6">A6 · 105 × 148 mm</option>
          </select></label><div className="book-calc-grid">
            {([['trimWidthMm', 'Trim width (mm)', '/trim/width'], ['trimHeightMm', 'Trim height (mm)', '/trim/height'],
              ['sheetWidthMm', 'Sheet width (mm)', '/sheet/width'], ['sheetHeightMm', 'Sheet height (mm)', '/sheet/height']] as const)
              .map(([key, label, pointer]) => <label key={key}>{label}<input inputMode="decimal" autoComplete="off" value={input[key]}
                aria-invalid={Boolean(fieldErrors[pointer])} aria-describedby={fieldErrors[pointer] ? `error-${key}` : undefined}
                onChange={(event) => updateDimension(key, event.target.value)} required />
                {fieldErrors[pointer] && <span className="book-calc-field-error" id={`error-${key}`}>{fieldErrors[pointer]}</span>}</label>)}
          </div><p className="book-calc-hint">Use direct decimal dimensions from 1 to 1,200 mm, with at most two fractional digits. Custom dimensions can be entered directly.</p>
          <label>Paper thickness (mm)<input inputMode="decimal" value={input.stockThicknessMm ?? ''} required
            onChange={(event) => update('stockThicknessMm', event.target.value)} /></label>
          <p className="book-calc-hint">Enter 0.01–2.00 mm. Thickness is used for the geometric spine estimate. Folding compression is not modeled.</p></fieldset>
          <fieldset><legend>Sheet margins · mm</legend><div className="book-calc-grid book-calc-grid--margins">
            {([['topMm', 'Top margin (mm)', '/sheet/margins/top'], ['rightMm', 'Right margin (mm)', '/sheet/margins/right'],
              ['bottomMm', 'Bottom margin (mm)', '/sheet/margins/bottom'], ['leftMm', 'Left margin (mm)', '/sheet/margins/left']] as const)
              .map(([key, label, pointer]) => <label key={key}>{label}<input inputMode="decimal" autoComplete="off" value={input.margins[key]}
                aria-invalid={Boolean(fieldErrors[pointer])} onChange={(event) => updateMargin(key, event.target.value)} required />
                {fieldErrors[pointer] && <span className="book-calc-field-error">{fieldErrors[pointer]}</span>}</label>)}
          </div><p className="book-calc-hint">Enter all four edges. Zero is allowed; omitted margins are not inferred.</p></fieldset>
          {error && <p className="book-calc-message" role="alert">{error}</p>}
          <button className="book-calc-button" type="submit" disabled={busy}>{busy ? 'Calculating…' : 'Calculate Book'}</button>
          <p className="book-calc-hint">After the first calculation, edits update the preview automatically.</p>
        </form>
        <section className="book-calc-card book-calc-actions" aria-label="Book project">
          <h2>Project and exports</h2>
          <div className="book-calc-action-row">
            <button type="button" disabled={!result || busy || saveUnknown || (isHistoricalRevision && !canRestore)}
              onClick={() => void saveProject()}>
              {isHistoricalRevision ? 'Restore as new revision' : saved ? 'Save new revision' : 'Save Book project'}
            </button>
            {saveUnknown && pendingSave.current && <button type="button" disabled={busy} onClick={() => void saveProject(true)}>Check save outcome</button>}
            <button type="button" disabled={!canExport} onClick={() => void download('PDF')}>Download PDF</button>
            <button type="button" disabled={!canExport} onClick={() => void download('SVG')}>Download SVG ZIP</button>
            <button type="button" disabled={!canExport} onClick={() => void download('CSV')}>Download page-order CSV</button>
          </div>
          {saved && <p>Project {saved.projectId} · revision {saved.revisionVersion}{!saved.current && ' · historical revision'}</p>}
          {saved && <div className="book-calc-action-row">
            <button type="button" disabled={busy} onClick={() => void loadHistory()}>View revision history</button>
          </div>}
          {history && history.projectId === saved?.projectId && <ul aria-label="Book revision history">
            {history.revisions.map(item => <li key={item.revisionId}>
              <button type="button" disabled={busy} onClick={() => void openProject(history.projectId, item.version)}>
                Revision {item.version}{item.current ? ' · current' : ''} · {new Date(item.createdAt).toLocaleString()}
              </button>
            </li>)}
          </ul>}
          <div className="book-calc-open">
            <label>Project ID<input value={projectId} onChange={(event) => setProjectId(event.target.value)} /></label>
            <label>Revision number<input type="number" min="1" value={revision} onChange={(event) => setRevision(event.target.value)} /></label>
            <button type="button" disabled={busy || !projectId.trim()} onClick={() => void openProject()}>Reopen Book</button>
          </div>
          <div className="book-calc-action-row">
            <button type="button" onClick={() => void loadProjects()}>List saved Books</button>
            {projectCursor && <button type="button" onClick={() => void loadProjects(true)}>More Books</button>}
          </div>
          {listLoaded && (projects.length ? <ul>{projects.map((project) => <li key={project.id}>
            <button type="button" onClick={() => { setProjectId(project.id); setRevision(String(project.currentVersion)); }}>
              {project.name} · revision {project.currentVersion}
            </button>
          </li>)}</ul> : <p>No saved Books found.</p>)}
          {notice && <p role="status">{notice}</p>}
        </section>
        </aside>
        </div>
      </>}
    </main>
  </div>;
}

function BookResults({ result }: { result: BookCalculation }) {
  const { design, sheetFit } = result;
  const slots = design.imposition.signatures.flatMap((signature) => signature.sheets.flatMap((sheet) => sheet.sides.flatMap((side) =>
    side.slots.map((slot) => ({ ...slot, signature: signature.index, sheet: sheet.index, side: side.name })))));
  return <section className="book-calc-results" aria-labelledby="book-results-title" aria-live="polite">
    <h2 id="book-results-title">Calculation results</h2>
    <p>{design.imposition.bindingType === 'SADDLE_STITCH' ? 'Saddle stitch' : 'Pamphlet stitch'}</p>
    <p className={`book-calc-fit book-calc-fit--${sheetFit.status.toLowerCase()}`} role="status">
      {sheetFit.status === 'FITS' ? 'Fits this sheet' : 'Does not fit this sheet'}
    </p>
    {sheetFit.outOfBoundsSlotIds.length > 0 && <p>Out-of-bounds slots: {sheetFit.outOfBoundsSlotIds.join(', ')}</p>}
    <dl className="book-calc-totals">
      <div><dt>Printed pages</dt><dd>{design.summary.printedPageCount}</dd></div>
      <div><dt>Blank page slots</dt><dd>{design.summary.blankPageCount}</dd></div>
      <div><dt>Physical sheets</dt><dd>{design.summary.physicalSheetCount}</dd></div>
      <div><dt>Physical leaves</dt><dd>{design.summary.physicalLeafCount}</dd></div>
      <div><dt>Signatures</dt><dd>{design.summary.signatureCount}</dd></div>
    </dl>
    <h3>Per-signature breakdown</h3><ul>{design.summary.signatures.map((signature) => <li key={signature.index}>
      Signature {signature.index}: {signature.printedPageCount} printed, {signature.blankPageCount} blank,
      {' '}{signature.physicalSheetCount} sheets, {signature.physicalLeafCount} leaves
    </li>)}</ul>
    <h3>Sheet layouts</h3>
    <p>Front and back are shown as viewed on the printed side. Test duplex orientation on a sample sheet before printing the full set.</p>
    <div className="book-calc-layouts">{design.imposition.signatures.flatMap((signature) => signature.sheets.map((sheet) =>
      <details key={`${signature.index}-${sheet.index}`} open={signature.index === 1 && sheet.index === 1}>
        <summary>Signature {signature.index}, sheet {sheet.index}</summary>
        <div className="book-calc-sides">{sheet.sides.map((side) => {
          const width = Number(sheet.widthMm);
          const height = Number(sheet.heightMm);
          const fontSize = Math.min(width, height) / 15;
          return <figure key={side.name}>
            <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label={`${side.name} sheet layout`}>
              <rect x="0" y="0" width={width} height={height} fill="#f3f1e9" stroke="#69766f" strokeWidth={fontSize / 18} />
              {side.slots.map((slot) => <g key={slot.slotId}>
                <rect x={Number(slot.xMm)} y={Number(slot.yMm)} width={Number(slot.widthMm)} height={Number(slot.heightMm)}
                  fill={slot.pageNumber === null ? '#e2e5e1' : '#fff'} stroke="#55746c" strokeWidth={fontSize / 18} />
                <text x={Number(slot.xMm) + Number(slot.widthMm) / 2} y={Number(slot.yMm) + Number(slot.heightMm) / 2}
                  textAnchor="middle" dominantBaseline="middle" fontSize={fontSize} fill="#243c35">
                  {slot.pageNumber === null ? 'Blank' : `Page ${slot.pageNumber}`}
                </text>
              </g>)}
              {design.marks.filter((mark) => mark.signatureIndex === signature.index && mark.sheetIndex === sheet.index && mark.side === side.name)
                .map((mark) => <circle key={mark.id} cx={Number(mark.xMm)}
                  cy={Number(mark.yBaseMm) + Number(mark.trimHeightMm) * mark.yOffsetNumerator / mark.yOffsetDenominator}
                  r={fontSize / 5} fill="#b24726" />)}
            </svg>
            <figcaption>{side.name === 'FRONT' ? 'Front' : 'Back'} · {side.slots.map((slot) => slot.pageNumber === null ? 'blank' : `page ${slot.pageNumber}`).join(' / ')}</figcaption>
          </figure>;
        })}</div>
      </details>))}</div>
    <h3>Imposition and page slots</h3><ol className="book-calc-slots" aria-label="Imposed page slots">{slots.map((slot) => <li key={slot.slotId}>
      Signature {slot.signature}, sheet {slot.sheet}, {slot.side}: {slot.pageNumber === null ? 'Blank page slot' : `Page ${slot.pageNumber}`}
    </li>)}</ol>
    <h3>{design.imposition.bindingType === 'SADDLE_STITCH' ? 'Staple marks' : 'Sewing-hole marks'}</h3>
    <ul>{design.marks.map((mark) => <li key={mark.id}>{mark.id} · signature {mark.signatureIndex}, sheet {mark.sheetIndex}, {mark.side}
      {' '}· x {mark.xMm} mm, y {mark.yBaseMm} mm + {mark.yOffsetNumerator}/{mark.yOffsetDenominator} of {mark.trimHeightMm} mm</li>)}</ul>
    <h3>Provisional material estimate</h3><p>{design.materials.basis}</p>
    <figure className="book-calc-cover">
      <svg viewBox={`0 0 ${Number(design.materials.coverWidthMm)} ${Number(design.materials.coverHeightMm)}`}
        role="img" aria-label="Cover and spine layout">
        <rect width={Number(design.materials.coverWidthMm)} height={Number(design.materials.coverHeightMm)} fill="#e6eee9" stroke="#55746c" />
        <rect x={(Number(design.materials.coverWidthMm) - Number(design.materials.spineWidthMm)) / 2} y="0"
          width={Number(design.materials.spineWidthMm)} height={Number(design.materials.coverHeightMm)} fill="#a65135" />
      </svg>
      <figcaption>Separate trimmed cover sheet · {design.materials.coverWidthMm} × {design.materials.coverHeightMm} mm · spine {design.materials.spineWidthMm} mm</figcaption>
    </figure>
    <ul><li>Body sheets: {design.materials.bodySheets}</li><li>Body paper mass: {design.materials.bodyPaperMassGrams} g (geometric estimate)</li>
      <li>Spine width: {design.materials.spineWidthMm} mm</li><li>Cover dimensions: {design.materials.coverWidthMm} × {design.materials.coverHeightMm} mm</li>
      <li>Cover mass: {design.materials.coverMassGrams} g</li><li>Staple estimate: {design.materials.stapleCount}</li>
      <li>Thread estimate: {design.materials.threadLengthMm} mm</li></ul>
    <h3>Tool estimates</h3>
    <ul>{design.tools.map((tool) => <li key={tool.name}>{tool.name} · {tool.quantity}</li>)}</ul>
    <h3>Assembly instructions</h3><ol>{design.instructions.map((instruction) => <li key={instruction.index}>{instruction.text}</li>)}</ol>
    <p className="book-calc-hint">Digital estimates only. Material suitability, printing and physical binding behavior are not verified.</p>
  </section>;
}
