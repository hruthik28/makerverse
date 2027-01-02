import { useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { AuthApiError } from '../../api/authClient';
import type { AuthUser } from '../../api/authClient';
import { calculateBrick, createSavedBrickConfiguration, exportBrick, exportSavedBrickRevision, getBrickCatalogue, getBrickRevisionHistory, getClassicBrickCatalogue, reopenBrickRevision, saveBrickRevision } from '../../api/brickClient';
import type { BrickCalculation, BrickCalculationInput, BrickCatalogue, BrickPlacementInput, BrickSavedConfiguration } from '../../api/brickClient';
import { BrickWorkbench } from './BrickWorkbench';
import { BrickPreview } from './BrickPreview';
import { StudioHeader } from '../StudioHeader';
import { StudioTemplates } from '../StudioTemplates';
import { readCurrentRevision, RevisionRecovery } from '../RevisionRecovery';
import { useAppSession } from '../../auth/AppSession';
import './brick-calculation.css';

type PlacementDraft = Omit<BrickPlacementInput, 'placementId' | 'x' | 'y' | 'z'> & {
  placementId: string; x: string; y: string; z: string;
};
type PendingBrickSave = { projectId: string | null; version: number | null; input: BrickCalculationInput; identity: string; deadline: string };
const mutationDeadline = () => new Date(Date.now() + 120_000).toISOString().replace(/\.(\d{3})Z$/, (_, ms: string) => `.${ms}000Z`);

function newPlacement(x = '0'): PlacementDraft {
  return { placementId: crypto.randomUUID(), partCode: 'unit', color: 'red', x, y: '0', z: '0', rotationCode: '0' };
}

const demoCoordinates: Record<string, Array<[number, number, number, string]>> = {
  House: [
    ...[0, 1, 2].flatMap((x): Array<[number, number, number, string]> => [[x, 0, 0, 'unit'], [x, 2, 0, 'unit']]),
    [0, 1, 0, 'unit'], [2, 1, 0, 'unit'], [0, 1, 1, 'unit'], [2, 1, 1, 'unit'],
    [0, 0, 1, 'unit'], [1, 0, 1, 'unit'], [2, 0, 1, 'unit'],
    [0, 2, 1, 'unit'], [1, 2, 1, 'unit'], [2, 2, 1, 'unit'],
    [0, 0, 2, 'plate2'], [1, 1, 2, 'plate2'], [0, 2, 2, 'plate2'],
  ],
  Bridge: [[0, 0, 0, 'unit'], [0, 0, 1, 'unit'], [4, 0, 0, 'unit'], [4, 0, 1, 'unit'],
    [0, 0, 2, 'plate2'], [2, 0, 2, 'plate2'], [4, 0, 2, 'plate2']],
  Tower: [[0, 0, 0, 'plate2'], [0, 0, 1, 'unit'], [1, 0, 1, 'unit'], [0, 0, 2, 'plate2'],
    [0, 0, 3, 'unit'], [1, 0, 3, 'unit'], [0, 0, 4, 'plate2'], [0, 0, 5, 'unit']],
};

const brickTemplates = [
  { id: 'House', revision: 1, label: 'House', aliases: ['house'], inputs: 'House layout · red unit and plate2 parts · fixed grid positions · 0° rotation' },
  { id: 'Bridge', revision: 1, label: 'Bridge', aliases: ['bridge'], inputs: 'Bridge layout · red unit and plate2 parts · fixed grid positions · 0° rotation' },
  { id: 'Tower', revision: 1, label: 'Tower', aliases: ['tower'], inputs: 'Tower layout · red unit and plate2 parts · fixed grid positions · 0° rotation' },
] as const;

export default function BrickCalculationPage() {
  const pendingSave = useRef<PendingBrickSave | null>(null);
  const [saveUnknown, setSaveUnknown] = useState(false);
  const { user: appUser, status: appStatus } = useAppSession();
  const [user, setUser] = useState<AuthUser | null>(null);
  const [sessionState, setSessionState] = useState<'checking' | 'signed-out' | 'ready' | 'unavailable'>('checking');
  const [placements, setPlacements] = useState<PlacementDraft[]>([newPlacement()]);
  const [inventory, setInventory] = useState<Record<string, string>>({});
  const [result, setResult] = useState<BrickCalculation | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Readonly<Record<string, string>>>({});
  const [savedProjectId, setSavedProjectId] = useState('');
  const [savedVersion, setSavedVersion] = useState<number | null>(null);
  const [reopenProjectId, setReopenProjectId] = useState('');
  const [reopenVersion, setReopenVersion] = useState('1');
  const [saveNotice, setSaveNotice] = useState('');
  const [conflict, setConflict] = useState(false);
  const [catalogues, setCatalogues] = useState<BrickCatalogue[]>([]);  const [catalogueVersion, setCatalogueVersion] = useState(2);  const catalogue = catalogues.find(item => item.version === catalogueVersion) ?? null;
  const [catalogueError, setCatalogueError] = useState('');
  const [savedRevisionId, setSavedRevisionId] = useState('');
  const [historicalRevision, setHistoricalRevision] = useState<BrickSavedConfiguration | null>(null);
  const [autoCalculate, setAutoCalculate] = useState(false);
  const calculationSequence = useRef(0);
  const lastCalculation = useRef('');
  const historical = historicalRevision !== null;
  const canRestore = historicalRevision !== null && catalogue?.releaseId === historicalRevision.configuration.catalogueRelease
    && catalogue.version === historicalRevision.configuration.catalogueVersion;

  useEffect(() => {
    setUser(appUser);
    setSessionState(appStatus === 'checking' ? 'checking' : appStatus === 'unavailable' ? 'unavailable' : appUser ? 'ready' : 'signed-out');
  }, [appUser, appStatus]);

  useEffect(() => {
    if (sessionState !== 'ready') return;
    let active = true;
    Promise.all([getClassicBrickCatalogue(), getBrickCatalogue()]).then((value) => { if (active) setCatalogues(value); })
      .catch(() => { if (active) setCatalogueError('The component catalogue could not be loaded. Refresh to retry.'); });
    return () => { active = false; };
  }, [sessionState]);

  function invalidate() {
    calculationSequence.current++;
    lastCalculation.current = '';
    setResult(null); setError(''); setFieldErrors({}); setSavedRevisionId(''); setSaveNotice('');
  }

  function loadDemo(name: string) {
    setConflict(false);
    setPlacements(demoCoordinates[name].map(([x, y, z, partCode]) => ({
      placementId: crypto.randomUUID(), partCode, color: 'red', x: String(x), y: String(y), z: String(z), rotationCode: '0',
    })));
    setInventory({}); setSavedProjectId(''); setSavedVersion(null); setHistoricalRevision(null);
    invalidate(); setSaveNotice(`Loaded ${name} demo as a new unsaved design.`);
  }

  function startEmpty() {
    setConflict(false);
    setPlacements([]); setInventory({}); setSavedProjectId(''); setSavedVersion(null); setHistoricalRevision(null);
    invalidate(); setSaveNotice('Started an empty, unsaved design.');
  }

  const inventoryKeys = useMemo(() => [...new Set(placements.map((p) => `${p.partCode}|${p.color}`))].sort(), [placements]);
  function buildInput(): BrickCalculationInput {
    const entries = inventoryKeys.flatMap((key) => {
      const value = inventory[key];
      if (value === undefined || value === '') return [];
      const [partCode, color] = key.split('|');
      return [{ partCode, color, availableQuantity: Number(value) }];
    });
    return { configuration: { studio: 'BRICK', catalogueVersion: historicalRevision?.configuration.catalogueVersion ?? catalogueVersion, placements: placements.map((p) => ({
      placementId: p.placementId, partCode: p.partCode, color: p.color,
      x: Number(p.x), y: Number(p.y), z: Number(p.z), rotationCode: p.rotationCode,
    })), inventory: entries } };
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy || !user) return;
    const sequence = ++calculationSequence.current;
    lastCalculation.current = JSON.stringify(buildInput());
    setAutoCalculate(true);
    setBusy(true); setError(''); setFieldErrors({}); setResult(null);
    try { const next = await calculateBrick(buildInput()); if (sequence === calculationSequence.current) setResult(next); }
    catch (reason) {
      if (reason instanceof AuthApiError && reason.status === 401) {
        setUser(null); setSessionState('signed-out'); setError('Your session expired. Sign in again to calculate a Brick design.');
      } else if (reason instanceof AuthApiError) { setError(reason.message); setFieldErrors(reason.fieldErrors); }
      else setError('The calculation could not be completed. Try again shortly.');
    } finally { if (sequence === calculationSequence.current) setBusy(false); }
  }

  useEffect(() => {
    if (!autoCalculate || !user || historical || placements.length === 0) return;
    const input = buildInput();
    const key = JSON.stringify(input);
    if (key === lastCalculation.current) return;
    const timer = window.setTimeout(() => {
      const sequence = ++calculationSequence.current;
      lastCalculation.current = key;
      calculateBrick(input).then(next => {
        if (sequence === calculationSequence.current) setResult(next);
      }).catch(() => {
        if (sequence === calculationSequence.current) setError('The updated construction could not be calculated.');
      });
    }, 600);
    return () => window.clearTimeout(timer);
  // The input is rebuilt when placements or inventory change.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [placements, inventory, autoCalculate, user, historical]);

  async function download(format: 'csv' | 'pdf') {
    if (!user || !result || result.status !== 'READY' || historical || busy      || (catalogueVersion !== 2 && (!savedRevisionId || !savedProjectId))) return;
    setBusy(true); setError('');
    try {
      const blob = catalogueVersion === 2 ? await exportBrick(buildInput(), format)        : await exportSavedBrickRevision(savedProjectId, savedRevisionId, format);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url; link.download = `makerverse-brick-${savedProjectId}-r${savedVersion}.${format}`;
      document.body.appendChild(link); link.click(); link.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (reason) {
      if (reason instanceof AuthApiError && reason.status === 401) {
        setUser(null); setSessionState('signed-out'); setError('Your session expired. Sign in again to export.');
      } else if (reason instanceof AuthApiError) { setError(reason.message); setFieldErrors(reason.fieldErrors); }
      else setError('The export could not be completed. Try again shortly.');
    } finally { setBusy(false); }
  }

  function applySaved(saved: BrickSavedConfiguration) {
    pendingSave.current = null; setSaveUnknown(false);
    setConflict(false); setError('');
    setCatalogueVersion(saved.configuration.catalogueVersion);    setSavedProjectId(saved.projectId); setSavedVersion(saved.currentVersion);
    setSavedRevisionId(saved.revisionId); setHistoricalRevision(saved.current ? null : saved);
    setReopenProjectId(saved.projectId); setReopenVersion(String(saved.revisionVersion));
    setPlacements(saved.configuration.placements.map((p) => ({ ...p, x: String(p.x), y: String(p.y), z: String(p.z) })));
    setInventory(Object.fromEntries(saved.configuration.inventory.map((item) =>
      [`${item.partCode}|${item.color}`, item.availableQuantity === null ? '' : String(item.availableQuantity)])));
    setResult(saved.calculation); setSaveNotice(`Opened revision ${saved.revisionVersion} using ${saved.configuration.catalogueRelease}.`);
  }

  async function saveDesign(retry = false) {
    if (!user || busy || (!retry && (!result || saveUnknown || (historical && !canRestore)))) return;
    const previous = historicalRevision?.configuration;
    const input: BrickCalculationInput = previous ? { configuration: {
      studio: 'BRICK', catalogueVersion: previous.catalogueVersion,
      placements: previous.placements,
      inventory: previous.inventory.flatMap(({ partCode, color, availableQuantity }) =>
        availableQuantity === null ? [] : [{ partCode, color, availableQuantity }]),
    } } : buildInput();
    const operation = retry ? pendingSave.current : { projectId: savedProjectId || null, version: savedVersion,
      input, identity: crypto.randomUUID(), deadline: mutationDeadline() };
    if (!operation) return;
    pendingSave.current = operation;
    setBusy(true); setError(''); setSaveNotice('');
    try {
      const saved = operation.projectId && operation.version !== null
        ? await saveBrickRevision(operation.projectId, operation.version, operation.input, operation.identity, operation.deadline)
        : await createSavedBrickConfiguration(operation.input, operation.identity, operation.deadline);
      pendingSave.current = null; setSaveUnknown(false);
      applySaved(saved);
      setSaveNotice(historicalRevision
        ? `Restored Brick revision ${historicalRevision.revisionVersion} as revision ${saved.revisionVersion}.`
        : `Saved Brick revision ${saved.revisionVersion} in ${saved.projectId}.`);
    } catch (reason) {
      if (reason instanceof AuthApiError && (reason.code === 'MUTATION_INTENT_CLOSED' || reason.code === 'MUTATION_WINDOW_CLOSED')) {
        pendingSave.current = null; setSaveUnknown(false); setError('The save closed without committing. You can start a new save.');
      } else if (retry) {
        setSaveUnknown(true); setError('The save outcome remains unknown. Check the same save again or reopen the project.');
      } else if (reason instanceof AuthApiError && reason.status === 401) {
        pendingSave.current = null;
        setUser(null); setSessionState('signed-out'); setError('Your session expired. Sign in again to save this design.');
      } else if (reason instanceof AuthApiError && reason.status === 409 && savedProjectId && savedVersion !== null) {
        pendingSave.current = null;
        setConflict(true); setError('The project changed. Review the latest saved revision before replacing your draft.');
      } else if (reason instanceof AuthApiError && reason.status < 500) { pendingSave.current = null; setError(reason.message); }
      else { setSaveUnknown(true); setError('Save outcome unknown. Check the same save before starting another.'); }
    } finally { setBusy(false); }
  }

  async function reopenRevision(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!user || busy || !reopenProjectId.trim() || !/^\d+$/.test(reopenVersion)) return;
    setBusy(true); setError(''); setSaveNotice('');
    try { applySaved(await reopenBrickRevision(reopenProjectId.trim(), Number(reopenVersion))); }
    catch (reason) {
      if (reason instanceof AuthApiError && reason.status === 401) {
        setUser(null); setSessionState('signed-out'); setError('Your session expired. Sign in again to reopen a Brick revision.');
      } else if (reason instanceof AuthApiError) setError(reason.message);
      else setError('The Brick revision could not be reopened.');
    } finally { setBusy(false); }
  }

  return <div className="brick-calc-page maker-studio maker-studio--brick">
    <a className="skip-link" href="#brick-main">Skip to main content</a>
    <StudioHeader studio="Brick" />
    <main id="brick-main" className="brick-calc-main maker-studio-main" tabIndex={-1}>
      <div className="studio-intro">
        <h1>Brick calculation</h1><p>Arrange synthetic grid parts, review digital stages, and save a revision to export its instructions and parts list.</p>
        <p className="brick-calc-caveat">Synthetic digital model only. It does not validate real-part compatibility, supply, physical assembly, or structural strength.</p></div>
      {sessionState === 'checking' && <p role="status">Checking your account…</p>}
      {sessionState === 'unavailable' && <p role="alert">Account status is unavailable. Refresh after the local service is running.</p>}
      {sessionState === 'signed-out' && appStatus === 'guest' && <section className="brick-calc-card"><h2>Guest session</h2><p>Brick calculations currently require an account. Your guest browsing session remains active across the workshop.</p><a href="#/projects">Back to studios</a></section>}
      {sessionState === 'signed-out' && appStatus !== 'guest' && <section className="brick-calc-card" aria-labelledby="brick-signin-title">
        <h2 id="brick-signin-title">Sign in to calculate a Brick design</h2><p>This local calculation requires an authenticated account.</p>
        <a className="brick-calc-button" href="#/auth">Sign in</a></section>}
      {sessionState === 'ready' && user && <>
        <p className="brick-calc-account">Signed in as <strong>{user.email}</strong> · <a href="#/auth">Account settings</a></p>
        <StudioTemplates templates={brickTemplates} onApply={name => {
          // Curated templates use the immutable classic catalogue supported by saved revisions.
          setCatalogueVersion(1);
          loadDemo(name);
        }} disabled={busy || saveUnknown || conflict || !catalogue || !catalogues.some(item => item.version === 1)} />
        {conflict && savedProjectId && savedVersion !== null && <RevisionRecovery disabled={busy}
          inspect={async () => {
            // The next revision after this draft may already have been pruned.
            const latest = await getBrickRevisionHistory(savedProjectId);
            return readCurrentRevision(version => reopenBrickRevision(savedProjectId, version), latest.currentVersion);
          }}
          describe={revision => <p>{revision.configuration.placements.length} {revision.configuration.placements.length === 1 ? 'placement' : 'placements'} · {revision.configuration.catalogueRelease}</p>}
          replace={applySaved} />}
        <div className="studio-layout">
        <div className="studio-stage brick-stage">
          <div className="brick-calc-downloads brick-starters" aria-label="Demonstration designs">            <button type="button" className="brick-calc-secondary" disabled={busy || saveUnknown || catalogueVersion === 2}
              onClick={() => { setCatalogueVersion(2); startEmpty(); }}>New expanded design</button>            <button type="button" className="brick-calc-secondary" disabled={busy || saveUnknown || catalogueVersion === 1}
              onClick={() => { setCatalogueVersion(1); startEmpty(); }}>New classic design</button>
            <button type="button" className="brick-calc-secondary" onClick={startEmpty} disabled={busy || saveUnknown}>Start empty design</button>
            {Object.keys(demoCoordinates).map((name) => <button type="button" className="brick-calc-secondary"
              key={name} onClick={() => loadDemo(name)} disabled={busy || saveUnknown || !catalogue}>Load {name} demo</button>)}
          </div>
          <BrickWorkbench placements={placements} parts={catalogue?.parts ?? []} disabled={busy || saveUnknown || historical} result={result}
            onChange={next => { setPlacements(next); invalidate(); }} />
          <BrickPreview placements={placements} parts={catalogue?.parts ?? []} bounds={result?.bounds} />
          {result && <BrickResults result={result} onDownload={download} busy={busy}
            canExport={Boolean(!historical && (catalogueVersion === 2 || (savedRevisionId && savedProjectId)))} />}
        </div>
        <aside className="studio-inspector" aria-label="Brick controls">
        {catalogueError && <p role="alert">{catalogueError}</p>}
        {!catalogue && !catalogueError && <p role="status">Loading component catalogue…</p>}
        <form className="brick-calc-card" onSubmit={(event) => void submit(event)}>
          <fieldset disabled={busy || saveUnknown}><legend>Optional inventory</legend>
            {inventoryKeys.length === 0 && <p>No placed part/color combinations yet.</p>}
            {inventoryKeys.map((key) => <label key={key}>Available quantity for {key.replace('|', ' / ')} (leave blank if unknown)
              <input type="number" min="0" step="1" value={inventory[key] ?? ''} onChange={(event) => {
                setInventory((current) => ({ ...current, [key]: event.target.value })); invalidate();
              }} /></label>)}
            <p className="brick-calc-hint">Blank means unknown. Enter 0 only when none are available.</p>
          </fieldset>
          {error && <p className="brick-calc-error" role="alert">{error}</p>}
          {fieldErrors['/configuration/placements'] && <p role="alert">{fieldErrors['/configuration/placements']}</p>}
          <button className="brick-calc-button" type="submit" disabled={busy || placements.length === 0 || !catalogue}>{busy ? 'Calculating…' : 'Calculate Brick design'}</button>
          <p className="brick-calc-hint">Calculations use the parts and positions shown in the workspace.</p>
        </form>
        <section className="brick-calc-card brick-save-card" aria-labelledby="brick-save-title">
          <h2 id="brick-save-title">Save or reopen a Brick revision</h2>
          <p>{catalogue?.version === 2 && !savedProjectId ? "The expanded workbench catalogue is available for calculations. Saving this release is not yet enabled." : "Saving is explicit. Revisions retain their exact immutable synthetic catalogue release."}</p>
          {historical && <p>{canRestore ? 'Restore this configuration as a new revision.'
            : 'This revision can be viewed. Restoration requires its catalogue release to be active.'}</p>}
          <button className="brick-calc-button" type="button" disabled={busy || saveUnknown || conflict || !result || (catalogue?.version === 2 && !savedProjectId) || (historical && !canRestore)}
            onClick={() => void saveDesign()}>
            {busy ? 'Saving…' : historical ? 'Restore as new revision' : savedVersion === null ? 'Save as Brick project'
              : `Save new revision (current ${savedVersion})`}
          </button>
          {savedProjectId && <p role="status">Saved project {savedProjectId}, revision {savedVersion}.</p>}
          <form onSubmit={(event) => void reopenRevision(event)}>
            <label>Brick project ID<input aria-label="Brick project ID" required value={reopenProjectId}
              onChange={(event) => setReopenProjectId(event.target.value)} /></label>
            <label>Revision number<input aria-label="Brick revision number" type="number" min="1" required value={reopenVersion}
              onChange={(event) => setReopenVersion(event.target.value)} /></label>
            <button className="brick-calc-secondary" type="submit" disabled={busy || saveUnknown}>Reopen saved revision</button>
          </form>
          {saveUnknown && pendingSave.current && <button type="button" disabled={busy} onClick={() => void saveDesign(true)}>Check save outcome</button>}
          {saveNotice && <p role="status">{saveNotice}</p>}
          {error && <p className="brick-calc-error" role="alert">{error}</p>}
        </section>
        </aside>
        </div>
      </>}
    </main>
  </div>;
}

function BrickResults({ result, onDownload, busy, canExport }: { result: BrickCalculation; onDownload: (format: 'csv' | 'pdf') => void; busy: boolean; canExport: boolean }) {
  return <section className="brick-calc-results" aria-labelledby="brick-results-title" aria-live="polite">
    <h2 id="brick-results-title">Calculation results</h2>
    <p role="status">{result.status === 'READY' ? 'Digital design ready' : 'Digital design blocked'} · {result.connected ? 'connected' : 'disconnected'} · {result.catalogueRelease}</p>
    {result.findings.length > 0 && <ul aria-label="Validation findings">{result.findings.map((finding, index) =>
      <li key={`${finding.code}-${index}`}>{finding.code}: {finding.targetIds.join(', ')}</li>)}</ul>}
    <h3>Derived inventory</h3><div className="brick-inventory-table"><table><thead><tr><th>Part</th><th>Color</th><th>Required</th><th>Available</th><th>Missing</th><th>Status</th></tr></thead><tbody>
      {result.inventory.map((line) => <tr key={`${line.partCode}-${line.color}`}><td>{line.partCode}</td>
        <td><span className="brick-inventory-color"><i aria-hidden="true" data-color={line.color} />{line.color}</span></td><td>{line.requiredQuantity}</td>
        <td>{line.availableQuantity ?? 'Unknown'}</td><td>{line.missingQuantity ?? 'Unknown'}</td><td><span className="brick-stock-state" data-state={line.state}>{line.state}</span></td></tr>)}</tbody></table></div>
    <h3>Placement bounds</h3><ul>{result.bounds.map((item) => <li key={item.placementId}>{item.placementId}: {item.bounds.minX},{item.bounds.minY},{item.bounds.minZ} to {item.bounds.maxX},{item.bounds.maxY},{item.bounds.maxZ}</li>)}</ul>
    {result.status === 'READY' && <><h3>Digital placement stages</h3>{result.stages.map((stage) => <section className="brick-calc-stage" key={stage.number} aria-label={`Stage ${stage.number}`}>
      <h4>Stage {stage.number}</h4><ol>{result.instructions.steps.filter((step) => step.stage === stage.number).map((step) =>
        <li key={step.placementId} value={step.sequence}>{step.placementId} · {step.partCode} ({step.color}) · {step.x},{step.y},{step.z} · {step.rotationDegrees}°</li>)}</ol>
    </section>)}
    {canExport && result.status === 'READY' ? <div className="brick-calc-downloads"><button type="button" disabled={busy} onClick={() => void onDownload('csv')}>Download parts CSV</button>
      <button type="button" disabled={busy} onClick={() => void onDownload('pdf')}>Download stage PDF</button></div>
      : result.status === 'READY' && <p>Save the current revision to export its parts and stages.</p>}
    <p className="brick-calc-caveat">Stages are a digital presentation sequence, not physically validated assembly instructions.</p></>}
  </section>;
}
