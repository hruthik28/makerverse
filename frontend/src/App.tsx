import { useEffect, useMemo, useRef, useState } from 'react';
import { getHealth } from './api/client';
import AuthExperience from './auth/AuthExperience';
import { useAppSession } from './auth/AppSession';
import PaperWorkspace from './studios/paper/PaperWorkspace';
import BookCalculationPage from './studios/book/BookCalculationPage';
import BrickCalculationPage from './studios/brick/BrickCalculationPage';
import ProjectListingPanel from './projects/ProjectListingPanel';
import ProjectDetailPanel from './projects/ProjectDetailPanel';
import BrickRevisionHistoryPanel from './studios/brick/BrickRevisionHistoryPanel';
import BrickRevisionViewPanel from './studios/brick/BrickRevisionViewPanel';
import { isLiveProjectListingRoute, liveBrickRevisionHistoryProjectId, liveBrickRevisionSelection, liveProjectDetailId } from './projects/listingFeature';

type Studio = 'paper' | 'book' | 'brick';
type Screen = 'dashboard' | 'new' | 'workspace' | 'materials' | 'validation' | 'instructions' | 'export' | 'auth' | 'paper-workspace' | 'book-calculation' | 'brick-calculation' | 'project-detail' | 'brick-revision-history' | 'brick-revision-view';
type Project = { id: string; name: string; studio: Studio; edited: string; created: string; sample: boolean };

const studioNames: Record<Studio, string> = { paper: 'Paper Studio', book: 'Book Studio', brick: 'Brick Studio' };
const studioEntries = [
  { studio: 'paper', href: '#/paper-workspace', description: 'Fold models and lay out printable nets.' },
  { studio: 'book', href: '#/book-calculation', description: 'Arrange pages and prepare binding sheets.' },
  { studio: 'brick', href: '#/brick-calculation', description: 'Build in 3D and review stages and parts.' },
] as const;
const reviewFindingLabels: Record<Studio, { snapshot: string; detail: string }> = {
  paper: { snapshot: 'Paper fit not checked', detail: 'Sheet fit has not been checked' },
  book: { snapshot: 'Binding fit not checked', detail: 'Binding fit has not been checked' },
  brick: { snapshot: 'Connections not checked', detail: 'Connections have not been checked' },
};
const seedProjects: Project[] = [
  { id: 'p1', name: 'Folded study / cube', studio: 'paper', edited: '2026-11-30T15:20:00Z', created: '2026-11-27T10:00:00Z', sample: true },
  { id: 'p2', name: 'Field notes, A5', studio: 'book', edited: '2026-11-28T12:15:00Z', created: '2026-11-25T09:30:00Z', sample: true },
  { id: 'p3', name: 'Garden kiosk', studio: 'brick', edited: '2026-11-26T16:45:00Z', created: '2026-11-20T08:20:00Z', sample: true },
];

function readLocation() {
  const hash = window.location.hash;
  const brickRevision = liveBrickRevisionSelection(hash, __MAKERVERSE_DISPOSABLE_LISTING_UI_ENABLED__);
  if (brickRevision) return { screen: 'brick-revision-view' as const, studio: 'brick' as const,
    id: brickRevision.projectId, revisionVersion: brickRevision.version, revisionId: brickRevision.revisionId, liveListing: true };
  const brickHistoryId = liveBrickRevisionHistoryProjectId(hash, __MAKERVERSE_DISPOSABLE_LISTING_UI_ENABLED__);
  if (brickHistoryId) return { screen: 'brick-revision-history' as Screen, studio: 'brick' as Studio,
    id: brickHistoryId, liveListing: true };
  const detailId = liveProjectDetailId(hash, __MAKERVERSE_DISPOSABLE_LISTING_UI_ENABLED__);
  if (detailId) return { screen: 'project-detail' as Screen, studio: 'paper' as Studio, id: detailId, liveListing: true };
  const route = hash.replace(/^#\/?/, '').split('/').filter(Boolean);
  const screen = ((route[0] || 'projects').split('?')[0]) as string;
  if (screen === 'auth' || screen === 'verify-email' || screen === 'reset-password') return { screen: 'auth' as Screen, studio: 'paper' as Studio, id: '' };
  if (screen === 'paper-workspace') return { screen: 'paper-workspace' as Screen, studio: 'paper' as Studio, id: '' };
  if (screen === 'book-calculation') return { screen: 'book-calculation' as Screen, studio: 'book' as Studio, id: '' };
  if (screen === 'brick-calculation') return { screen: 'brick-calculation' as Screen, studio: 'brick' as Studio, id: '' };
  if (screen === 'new') return { screen: 'new' as Screen, studio: 'paper' as Studio, id: '' };
  if (screen === 'workspace') return { screen: 'workspace' as Screen, studio: (route[2] || 'paper') as Studio, id: route[1] || 'p1' };
  if (['materials', 'validation', 'instructions', 'export'].includes(screen)) return { screen: screen as Screen, studio: (route[2] || 'paper') as Studio, id: route[1] || 'p1' };
  return { screen: 'dashboard' as Screen, studio: 'paper' as Studio, id: '',
    liveListing: isLiveProjectListingRoute(window.location.hash, __MAKERVERSE_DISPOSABLE_LISTING_UI_ENABLED__) };
}

function routeFor(screen: Screen, id = 'p1', studio: Studio = 'paper') {
  if (screen === 'dashboard') return '#/projects';
  if (screen === 'new') return '#/new';
  if (screen === 'auth') return '#/auth';
  return `#/${screen}/${id}/${studio}`;
}

function App() {
  const { status: sessionStatus } = useAppSession();
  const [serviceState, setServiceState] = useState<'checking' | 'available' | 'unavailable'>('checking');
  const [route, setRoute] = useState(readLocation);
  const [projects, setProjects] = useState(seedProjects);
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<'all' | Studio>('all');
  const [sort, setSort] = useState<'edited' | 'created' | 'name'>('edited');
  const [panel, setPanel] = useState<'properties' | 'materials' | 'checks' | 'steps'>('properties');
  const [view, setView] = useState<'net' | 'model'>('net');
  const [toast, setToast] = useState('');
  const [confirming, setConfirming] = useState<Project | null>(null);
  const [newName, setNewName] = useState('');
  const [newStudio, setNewStudio] = useState<Studio>('paper');
  const [mobilePanel, setMobilePanel] = useState(false);
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const update = () => setRoute(readLocation());
    window.addEventListener('hashchange', update);
    return () => window.removeEventListener('hashchange', update);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    let disposed = false;
    const timeout = window.setTimeout(() => controller.abort(), 2500);
    getHealth(controller.signal).then(() => setServiceState('available')).catch(() => {
      if (disposed) return;
      setServiceState('unavailable');
    });
    return () => { disposed = true; window.clearTimeout(timeout); controller.abort(); };
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(''), 3200);
    return () => window.clearTimeout(timer);
  }, [toast]);

  useEffect(() => {
    if (confirming) dialogRef.current?.showModal();
    else if (dialogRef.current?.open) dialogRef.current.close();
  }, [confirming]);

  const current = projects.find((item) => item.id === route.id) ?? projects[0];
  const studio = route.screen === 'new' ? newStudio : (current?.studio ?? route.studio);
  const visibleProjects = useMemo(() => {
    const normalized = query.trim().toLocaleLowerCase();
    const results = projects.filter((project) =>
      project.name.toLocaleLowerCase().includes(normalized) && (filter === 'all' || project.studio === filter),
    );
    return results.sort((a, b) => {
      if (sort === 'name') return a.name.localeCompare(b.name);
      return new Date(sort === 'created' ? b.created : b.edited).getTime() - new Date(sort === 'created' ? a.created : a.edited).getTime();
    });
  }, [projects, query, filter, sort]);

  function notify(message: string) { setToast(message); }
  function createProject(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (sessionStatus === 'account') {
      window.location.hash = studioEntries.find(entry => entry.studio === newStudio)!.href;
      return;
    }
    const name = newName.trim();
    if (!name) return;
    const now = new Date().toISOString();
    const project: Project = { id: `local-${Date.now()}`, name, studio: newStudio, edited: now, created: now, sample: false };
    setProjects((items) => [project, ...items]);
    setNewName('');
    window.location.hash = routeFor('workspace', project.id, project.studio);
    notify('Project added to this prototype session. It is not saved.');
  }
  function renameProject(project: Project) {
    const next = window.prompt('Project name', project.name);
    if (next?.trim()) {
      setProjects((items) => items.map((item) => item.id === project.id ? { ...item, name: next.trim(), sample: false } : item));
      notify('Name changed in this prototype session only.');
    }
  }
  function deleteProject() {
    if (!confirming) return;
    const removed = confirming;
    setProjects((items) => items.filter((item) => item.id !== removed.id));
    setConfirming(null);
    if (route.id === removed.id) window.location.hash = '#/projects';
    notify('Project removed from this prototype session.');
  }

  const activePage = route.screen === 'dashboard' || route.screen === 'new';
  const title = route.screen === 'dashboard' ? 'Your projects'
    : route.screen === 'new' ? 'Start a project'
      : route.screen === 'materials' ? 'Materials & parts'
        : route.screen === 'validation' ? 'Design review'
          : route.screen === 'instructions' ? 'Build instructions'
              : route.screen === 'export' ? 'Export preview'
                : route.screen === 'project-detail' ? 'Project details'
                  : route.screen === 'brick-revision-history' ? 'Brick revision history'
                    : route.screen === 'brick-revision-view' ? `Brick revision ${route.revisionVersion}`
              : 'Workspace';

  useEffect(() => {
    const pageTitle = route.screen === 'auth' ? 'Account'
      : route.screen === 'book-calculation' ? 'Book calculation'
        : route.screen === 'brick-calculation' ? 'Brick calculation'
          : route.screen === 'workspace' ? (current?.name ?? 'Workspace')
            : title;
    document.title = `${pageTitle} | MAKERVERSE`;
  }, [route.screen, current?.name, title]);

  if (route.screen === 'auth') return <AuthExperience key={window.location.hash.split('?')[0]} />;
  if (route.screen === 'paper-workspace') return <PaperWorkspace />;
  if (route.screen === 'book-calculation') return <BookCalculationPage />;
  if (route.screen === 'brick-calculation') return <BrickCalculationPage />;

  return (
    <div className="app-frame">
      <a className="skip-link" href="#main-content">Skip to main content</a>
      <header className="topbar">
        <a className="brand" href="#/projects" aria-label="MAKERVERSE projects home">
          <span className="brand-mark" aria-hidden="true"><span /><span /><span /></span>
          <span className="brand-word">makerverse</span>
        </a>
        <div className="topbar-context">
          {activePage ? <span className="crumb">Project room</span> : route.screen === 'project-detail' ? <>
            <a className="crumb-link" href="#/projects?mode=live">Projects</a><span className="crumb-divider">/</span>
            <span className="crumb-project">Project details</span>
          </> : route.screen === 'brick-revision-history' || route.screen === 'brick-revision-view' ? <>
            <a className="crumb-link" href={`#/projects/${route.id}?mode=live`}>Brick project</a><span className="crumb-divider">/</span>
            {route.screen === 'brick-revision-view' ? <><a className="crumb-link" href={`#/brick/projects/${route.id}/revisions?mode=live`}>Revision history</a>
              <span className="crumb-divider">/</span><span className="crumb-project">Revision {route.revisionVersion}</span></>
              : <span className="crumb-project">Revision history</span>}
          </> : <>
            <a className="crumb-link" href="#/projects">Projects</a><span className="crumb-divider">/</span>
            <span className="crumb-project">{current?.name ?? 'Untitled project'}</span>
            <span className={`studio-tag studio-tag--${studio}`}>{studioNames[studio]}</span>
          </>}
        </div>
        <div className="topbar-actions">
          <span className="prototype-pill"><span aria-hidden="true" />{sessionStatus === 'account' ? 'Acceptance' : 'Prototype'}</span>
          <button className="avatar-button" type="button" aria-label={sessionStatus === 'guest' ? 'Guest account options' : sessionStatus === 'account' ? 'Account' : 'Sign in or manage your account'} onClick={() => { window.location.hash = '#/auth'; }}>{sessionStatus === 'guest' ? 'Guest' : sessionStatus === 'account' || route.liveListing ? 'Account' : 'Sign in'}</button>
        </div>
      </header>

      <div className={`prototype-note ${activePage ? 'prototype-note--wide' : ''}`} role="note">
        <span className="prototype-note-mark" aria-hidden="true">i</span>
        {route.screen === 'brick-revision-history' || route.screen === 'brick-revision-view'
          ? 'Disposable integration view. Brick revision data is read only.'
          : route.liveListing ? 'Manage saved project metadata.'
          : sessionStatus === 'account' ? 'Account workspace. Open a studio to work with your saved designs where available.'
          : 'Prototype preview. Sample designs are illustrations; changes stay in this browser session.'}
      </div>

      {activePage && <p className={`service-status service-status--${serviceState}`} role="status" aria-live="polite">
        {serviceState === 'checking' ? 'Checking application service…'
          : route.liveListing ? serviceState === 'available' ? 'Application service connected; saved metadata is loaded for this signed-in owner.' : 'Application service unavailable. Saved project metadata cannot be loaded.'
            : sessionStatus === 'account' ? serviceState === 'available' ? 'Application service connected.' : 'Application service unavailable. Try again shortly.'
            : serviceState === 'available' ? 'Application service connected; project features remain prototype-only.'
              : 'Application service unavailable. Refresh after the local services are running. Project features remain prototype-only.'}
      </p>}

      {activePage ? (
        <div className="page-layout">
          <aside className="project-rail" aria-label="Project navigation">
            <div className="rail-top"><span className="rail-label">Workspace</span><a className="rail-link is-current" href="#/projects" aria-current="page"><span className="rail-icon" aria-hidden="true">▦</span>Projects</a></div>
            <div className="rail-bottom"><span className="rail-label">Studios</span><a className="rail-link" href="#/paper-workspace">Open Paper workspace</a>
              {(['paper', 'book', 'brick'] as Studio[]).map((key) => <button className="rail-link" type="button" key={key} onClick={() => { setNewStudio(key); window.location.hash = '#/new'; }}><span className={`studio-dot studio-dot--${key}`} aria-hidden="true" />{studioNames[key]}</button>)}
            </div>
            <p className="rail-footnote"><a href="/landing.html">About MAKERVERSE</a></p>
          </aside>

          <main id="main-content" className={`dashboard-main${route.screen === 'dashboard' ? ' dashboard-studios' : ''}`} tabIndex={-1}>
            {route.screen === 'new' ? <>
              <div className="page-heading page-heading--narrow">
                <div><p className="eyebrow">New work</p><h1>{title}</h1><p className="lede">{sessionStatus === 'account' ? 'Choose a studio to open its workspace.' : 'Choose a studio and give this project a name. You can start from a supported example in the next step.'}</p></div>
              </div>
              <form className="project-form" onSubmit={createProject}>
                {sessionStatus !== 'account' && <>
                <label className="field-label" htmlFor="project-name">Project name</label>
                <input id="project-name" name="projectName" autoComplete="off" value={newName} onChange={(event) => setNewName(event.target.value)} placeholder="e.g. Weekend paper lantern…" />
                </>}
                <fieldset className="studio-picker">
                  <legend>Choose a studio</legend>
                  <StudioChoice studio="paper" selected={newStudio === 'paper'} onChoose={setNewStudio} title="Paper Studio" subtitle="Foldable models and printable nets" mark="P" />
                  <StudioChoice studio="book" selected={newStudio === 'book'} onChoose={setNewStudio} title="Book Studio" subtitle="Small books, signatures and bindings" mark="B" />
                  <StudioChoice studio="brick" selected={newStudio === 'brick'} onChoose={setNewStudio} title="Brick Studio" subtitle="Structures from a curated parts catalogue" mark="▧" />
                </fieldset>
                <div className="form-actions"><a className="button button--quiet" href="#/projects">Cancel</a><button className="button button--primary" type="submit" disabled={sessionStatus !== 'account' && !newName.trim()}>{sessionStatus === 'account' ? 'Open studio' : 'Create project'} <span aria-hidden="true">↗</span></button></div>
                <p className="prototype-caption">{sessionStatus === 'account' ? 'Save from the studio when persistence is available.' : 'This creates a temporary project in the current prototype session only.'}</p>
              </form>
            </> : <>
              <div className="page-heading">
                <div><p className="eyebrow">Project room</p><h1>{route.liveListing ? 'Your saved projects' : title}</h1><p className="lede">{route.liveListing ? 'Browse project metadata saved to your account.' : 'Find your work and pick up where the last idea left off.'}</p></div>
                <div className="dashboard-actions">
                  {__MAKERVERSE_DISPOSABLE_LISTING_UI_ENABLED__ && <a className="button button--secondary" href={route.liveListing ? '#/projects' : '#/projects?mode=live'}>{route.liveListing ? 'Prototype dashboard' : 'View saved projects'}</a>}
                  {!route.liveListing && <a className="button button--primary" href="#/new"><span aria-hidden="true">＋</span> New project</a>}
                </div>
              </div>
              <nav className="studio-entry-grid" aria-label="Open a studio">
                {studioEntries.map(({ studio: key, href, description }) =>
                  <a className={`studio-entry studio-entry--${key}`} key={key} href={href}>
                    <div className="studio-entry-art" aria-hidden="true">
                      {key === 'paper' ? <PaperCanvas view="net" /> : key === 'book' ? <BookCanvas /> : <BrickCanvas />}
                    </div>
                    <div className="studio-entry-copy"><strong>{studioNames[key]}</strong><span>{description}</span></div>
                    <span className="studio-entry-arrow" aria-hidden="true">↗</span>
                  </a>)}
              </nav>
              {route.liveListing ? <ProjectListingPanel /> : sessionStatus === 'account' ? <section className="empty-state">
                <h2>Continue in a studio</h2>
                <p>Open Book or Brick to access save and revision controls when acceptance persistence is enabled.</p>
              </section> : <>
              <section className="project-tools" aria-label="Project list controls">
                <label className="search-control"><span className="search-icon" aria-hidden="true">⌕</span><span className="visually-hidden">Search projects by name</span><input type="search" name="projectSearch" autoComplete="off" placeholder="Search projects…" value={query} onChange={(event) => setQuery(event.target.value)} /></label>
                <div className="filter-control"><label htmlFor="studio-filter">Studio</label><select id="studio-filter" value={filter} onChange={(event) => setFilter(event.target.value as 'all' | Studio)}><option value="all">All studios</option><option value="paper">Paper</option><option value="book">Book</option><option value="brick">Brick</option></select></div>
                <div className="filter-control"><label htmlFor="sort-projects">Sort by</label><select id="sort-projects" value={sort} onChange={(event) => setSort(event.target.value as typeof sort)}><option value="edited">Last edited</option><option value="created">Newest created</option><option value="name">Project name</option></select></div>
              </section>
              {visibleProjects.length ? <>
                <div className="list-heading" aria-hidden="true"><span>Project</span><span>Studio</span><span>Last edited</span><span className="list-action-label">Actions</span></div>
                <ul className="project-list" aria-label="Projects">
                  {visibleProjects.map((project) => <li className="project-row" key={project.id}>
                    <div className={`project-stamp project-stamp--${project.studio}`} aria-hidden="true"><span>{project.studio === 'paper' ? '◇' : project.studio === 'book' ? '▤' : '▦'}</span></div>
                    <div className="project-row-main"><a href={routeFor('workspace', project.id, project.studio)} className="project-name">{project.name}</a><span className="project-subtitle">{project.sample ? 'Sample project' : 'Prototype session'}</span></div>
                    <span className={`project-studio project-studio--${project.studio}`}>{studioNames[project.studio]}</span>
                    <time className="project-date" dateTime={project.edited}>{formatDate(project.edited)}</time>
                    <div className="row-actions"><button className="icon-button" type="button" aria-label={`Rename ${project.name}`} onClick={() => renameProject(project)}>Rename</button><button className="icon-button icon-button--danger" type="button" aria-label={`Delete ${project.name}`} onClick={() => setConfirming(project)}>Delete</button></div>
                  </li>)}
                </ul>
              </> : <div className="empty-state"><span className="empty-mark" aria-hidden="true">⌕</span><h2>No projects match</h2><p>Try another name or clear the studio filter.</p><button type="button" className="button button--secondary" onClick={() => { setQuery(''); setFilter('all'); }}>Clear filters</button></div>}
              <p className="sample-footnote">Sample projects help show the dashboard layout. They are not stored project data.</p>
              </>}
            </>}
          </main>
        </div>
      ) : route.screen === 'project-detail' ? (
        <main id="main-content" className="dashboard-main project-detail-main" tabIndex={-1}>
          <ProjectDetailPanel projectId={route.id} />
        </main>
      ) : route.screen === 'brick-revision-history' ? (
        <main id="main-content" className="dashboard-main project-detail-main" tabIndex={-1}>
          <BrickRevisionHistoryPanel projectId={route.id} />
        </main>
      ) : route.screen === 'brick-revision-view' ? (
        <main id="main-content" className="dashboard-main project-detail-main" tabIndex={-1}>
          <BrickRevisionViewPanel projectId={route.id} version={route.revisionVersion!} revisionId={route.revisionId!} />
        </main>
      ) : current ? (
        <div className={`workspace-shell workspace-shell--${studio}`}>
          <aside className="workspace-nav" aria-label="Project sections">
            <a className="back-projects" href="#/projects"><span aria-hidden="true">←</span> Projects</a>
            <div className="project-nav-name"><span className={`mini-mark mini-mark--${studio}`} aria-hidden="true">{studio === 'paper' ? '◇' : studio === 'book' ? '▤' : '▦'}</span><span>{current.name}</span></div>
            <nav className="section-nav" aria-label="Workspace sections">
              <a href={routeFor('workspace', current.id, studio)} aria-current={route.screen === 'workspace' ? 'page' : undefined} className={route.screen === 'workspace' ? 'active' : ''}><span aria-hidden="true">⌘</span> Design</a>
              <a href={routeFor('materials', current.id, studio)} aria-current={route.screen === 'materials' ? 'page' : undefined} className={route.screen === 'materials' ? 'active' : ''}><span aria-hidden="true">▤</span> Materials</a>
              <a href={routeFor('validation', current.id, studio)} aria-current={route.screen === 'validation' ? 'page' : undefined} className={route.screen === 'validation' ? 'active' : ''}><span aria-hidden="true">✓</span> Design review <span className="nav-count">2</span></a>
              <a href={routeFor('instructions', current.id, studio)} aria-current={route.screen === 'instructions' ? 'page' : undefined} className={route.screen === 'instructions' ? 'active' : ''}><span aria-hidden="true">☷</span> Instructions</a>
            </nav>
            <div className="nav-bottom"><button type="button" className="panel-shortcut" onClick={() => setMobilePanel((value) => !value)} aria-expanded={mobilePanel} aria-controls="workspace-inspector" aria-label={`${mobilePanel ? 'Hide' : 'Show'} workspace properties`}>Properties <span aria-hidden="true">{mobilePanel ? '−' : '+'}</span></button><a className="nav-export" href={routeFor('export', current.id, studio)}>Export preview <span aria-hidden="true">↗</span></a></div>
          </aside>

          <main id="main-content" className="workspace-main" tabIndex={-1}>
            <div className="workspace-head">
              <div className="workspace-title-block"><p className="eyebrow">{studioNames[studio]}</p><h1>{route.screen === 'workspace' ? current.name : title}</h1></div>
              <div className="workspace-actions"><span className="sample-indicator"><span aria-hidden="true">●</span> Sample review · not calculated</span><button className="button button--secondary" type="button" disabled title="Saving is not connected in this prototype">Save unavailable</button><a className="button button--primary" href={routeFor('export', current.id, studio)}>Preview export</a></div>
            </div>

            {route.screen === 'workspace' ? <>
              <StudioToolbar studio={studio} view={view} setView={setView} onNotice={notify} />
              <div className={`work-area work-area--${studio} ${mobilePanel ? 'work-area--panel-open' : ''}`}>
                <section className={`canvas canvas--${studio}`} aria-label={`${studioNames[studio]} sample work surface`}>
                  <div className="canvas-caption"><span>Sample illustration</span><span>Not a calculated design</span></div>
                  {studio === 'paper' ? <PaperCanvas view={view} /> : studio === 'book' ? <BookCanvas /> : <BrickCanvas />}
                  {studio === 'brick' && <div className="brick-scene-label"><span className="brick-swatch"/>Sample structure <span>· not placed parts</span></div>}
                  <div className="canvas-controls"><button type="button" className="canvas-control" aria-label="Zoom out (illustrative only)" onClick={() => notify('Zoom is illustrative in this prototype.')}>−</button><span>Fit view</span><button type="button" className="canvas-control" aria-label="Zoom in (illustrative only)" onClick={() => notify('Zoom is illustrative in this prototype.')}>＋</button><span className="canvas-scale">100%</span></div>
                </section>
                <Inspector studio={studio} panel={panel} setPanel={setPanel} mobileOpen={mobilePanel} onNotice={notify} />
              </div>
            </> : <SecondaryScreen screen={route.screen} studio={studio} project={current} onNotice={notify} />}
          </main>
        </div>
      ) : (
        <main id="main-content" className="missing-project" tabIndex={-1}><p className="eyebrow">Project unavailable</p><h1>This sample project is no longer here.</h1><a className="button button--primary" href="#/projects">Back to projects</a></main>
      )}

      <dialog ref={dialogRef} className="confirm-dialog" onCancel={() => setConfirming(null)} aria-labelledby="delete-title" aria-describedby="delete-copy">
        <div className="dialog-mark" aria-hidden="true">!</div><h2 id="delete-title">Delete {confirming?.name}?</h2><p id="delete-copy">This removes the sample from this prototype session. Project deletion in the real product is permanent.</p><div className="dialog-actions"><button className="button button--secondary" type="button" onClick={() => setConfirming(null)}>Keep project</button><button className="button button--danger" type="button" onClick={deleteProject}>Delete project</button></div>
      </dialog>
      {toast && <div className="toast" role="status" aria-live="polite">{toast}</div>}
    </div>
  );
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(value));
}

function StudioChoice({ studio, selected, onChoose, title, subtitle, mark }: { studio: Studio; selected: boolean; onChoose: (value: Studio) => void; title: string; subtitle: string; mark: string }) {
  return <label className={`studio-choice ${selected ? 'is-selected' : ''}`}>
    <input type="radio" name="studio" value={studio} checked={selected} onChange={() => onChoose(studio)} />
    <span className={`choice-mark choice-mark--${studio}`} aria-hidden="true">{mark}</span>
    <span className="choice-copy"><strong>{title}</strong><span>{subtitle}</span></span>
    <span className="choice-radio" aria-hidden="true" />
  </label>;
}

function StudioToolbar({ studio, view, setView, onNotice }: { studio: Studio; view: 'net' | 'model'; setView: (value: 'net' | 'model') => void; onNotice: (value: string) => void }) {
  return <div className="studio-toolbar" aria-label={`${studioNames[studio]} tools`}>
    <div className="toolbar-group">
      {studio === 'paper' ? <><span className="toolbar-label">View</span><div className="segmented-control" role="group" aria-label="Paper view"><button className={view === 'net' ? 'selected' : ''} type="button" aria-pressed={view === 'net'} onClick={() => setView('net')}>Net</button><button className={view === 'model' ? 'selected' : ''} type="button" aria-pressed={view === 'model'} onClick={() => setView('model')}>Model</button></div><span className="toolbar-divider" /><button type="button" className="tool-button" onClick={() => onNotice('Selection tools are visual examples only.')}>Select</button><button type="button" className="tool-button" onClick={() => onNotice('Panel adjustment is not implemented.')}>Move panel</button></>
        : studio === 'book' ? <><span className="toolbar-label">Layout</span><button type="button" className="tool-button tool-button--selected" onClick={() => onNotice('The spread is a static layout illustration.')}>Page imposition</button><span className="toolbar-divider" /><button type="button" className="tool-button" onClick={() => onNotice('Page editing is not implemented.')}>Page order</button></>
          : <><span className="toolbar-label">Build</span><button type="button" className="tool-button tool-button--selected" onClick={() => onNotice('Placement is not implemented.')}>Select part</button><button type="button" className="tool-button" onClick={() => onNotice('Placement is not implemented.')}>Place</button><span className="toolbar-divider" /><button type="button" className="tool-button" onClick={() => onNotice('Rotation is not implemented.')}>Rotate</button><button type="button" className="tool-button" onClick={() => onNotice('Grid snapping is not implemented.')}>Grid on</button></>}
    </div>
    <button type="button" className="toolbar-help" onClick={() => onNotice('This is a presentation-only prototype.')}>Prototype guide <span aria-hidden="true">?</span></button>
  </div>;
}

function PaperCanvas({ view }: { view: 'net' | 'model' }) {
  return view === 'net' ? <div className="paper-sheet" role="img" aria-label="Static sample unfolded paper cube with six panels, side glue tabs, cut lines, and dashed fold lines.">
    <svg viewBox="0 0 590 430" className="paper-net" aria-hidden="true">
      <g className="cut-line">
        <path d="M180 65 L280 65 L280 165 L180 165 Z M280 65 L380 65 L380 165 L280 165 Z M80 165 L180 165 L180 265 L80 265 Z M180 165 L280 165 L280 265 L180 265 Z M280 165 L380 165 L380 265 L280 265 Z M380 165 L480 165 L480 265 L380 265 Z M180 265 L280 265 L280 365 L180 365 Z" />
        <path d="M180 65 L195 45 L265 45 L280 65 M380 65 L395 45 L465 45 L480 65 M80 165 L62 180 L62 250 L80 265 M480 165 L498 180 L498 250 L480 265 M180 365 L195 385 L265 385 L280 365 M380 165 L398 180 L398 250 L380 265 M180 165 L195 145 L265 145 L280 165" />
      </g>
      <g className="fold-line"><path d="M180 65 V165 M280 65 V165 M180 165 H280 M80 165 H180 M280 165 H380 M380 165 H480 M180 265 H280" /></g>
      <g className="panel-labels"><text x="215" y="122">01</text><text x="315" y="122">02</text><text x="115" y="222">03</text><text x="215" y="222">04</text><text x="315" y="222">05</text><text x="415" y="222">06</text><text x="215" y="322">07</text></g>
      <g className="tab-labels"><text x="217" y="59">TAB</text><text x="414" y="59">TAB</text><text x="68" y="220">TAB</text><text x="458" y="220">TAB</text><text x="218" y="379">TAB</text></g>
    </svg>
    <div className="sheet-dim sheet-dim--horizontal"><span>100 mm · sample</span></div><div className="sheet-dim sheet-dim--vertical"><span>100 mm · sample</span></div>
  </div> : <div className="paper-model" role="img" aria-label="Static isometric illustration representing a paper cube sample; not generated geometry."><svg viewBox="0 0 400 330" aria-hidden="true"><path d="M200 42 318 106 200 170 82 106Z" className="model-face model-face--top"/><path d="M82 106 200 170 200 302 82 237Z" className="model-face model-face--left"/><path d="M200 170 318 106 318 237 200 302Z" className="model-face model-face--right"/><path d="M200 42 318 106 200 170 82 106Z M82 106V237L200 302L318 237V106" className="model-edge"/></svg><span className="model-caption">Folded form · illustrative only</span></div>;
}

function BookCanvas() {
  return <div className="book-layout" role="img" aria-label="Static sample book imposition with eight labeled page panels and a center fold. The layout is not calculated.">
    <div className="book-sheet-head"><span>Sample sheet 01</span><span>A3 landscape · illustration</span></div>
    <div className="book-pages"><Page number="8"/><Page number="1"/><Page number="2"/><Page number="7"/><Page number="6"/><Page number="3"/><Page number="4"/><Page number="5"/></div>
    <div className="book-fold"><span>Fold line</span></div>
    <div className="book-layout-foot"><span>Outside spread</span><span>8 page positions · sample only</span></div>
  </div>;
}
function Page({ number }: { number: string }) { return <div className="book-page"><span className="page-number">{number}</span><span className="page-copy-lines"><i/><i/><i/><i/></span></div>; }

function BrickCanvas() {
  const rows = Array.from({ length: 5 }, (_, row) => Array.from({ length: 7 }, (_, column) => ({ row, column })));
  return <div className="brick-scene" aria-label="Static decorative grid and house illustration. Parts, connections, and structure are not calculated.">
    <div className="brick-grid" aria-hidden="true">{rows.flat().map(({ row, column }) => <span key={`${row}-${column}`} style={{ gridRow: row + 1, gridColumn: column + 1 }} />)}</div>
    <svg className="brick-house" viewBox="0 0 490 350" role="img" aria-labelledby="brick-title brick-desc"><title id="brick-title">Sample garden kiosk</title><desc id="brick-desc">Decorative blocks suggest walls, a roof, and a doorway; they do not represent real catalogue parts.</desc><g className="brick-roof"><path d="M85 142 244 46 405 142 365 166 244 94 125 166Z"/><path d="M125 166 244 94V135L125 207Z"/><path d="M244 94 365 166V207L244 135Z"/></g><g className="brick-walls"><path d="M125 166 244 207V323L125 280Z"/><path d="M244 207 365 166V280L244 323Z"/><path d="M244 207 294 190V278L244 295Z" className="brick-door"/></g><g className="brick-lines"><path d="M125 204 244 245 365 204 M125 242 244 283 365 242 M165 180V293 M205 193V307 M285 194V309 M325 180V293 M165 122 244 77 326 123"/></g></svg>
  </div>;
}

function Inspector({ studio, panel, setPanel, mobileOpen, onNotice }: { studio: Studio; panel: 'properties' | 'materials' | 'checks' | 'steps'; setPanel: (value: 'properties' | 'materials' | 'checks' | 'steps') => void; mobileOpen: boolean; onNotice: (value: string) => void }) {
  return <aside id="workspace-inspector" className={`inspector ${mobileOpen ? 'inspector--mobile-open' : ''}`} aria-label="Workspace inspector">
    <div className="inspector-tabs" role="group" aria-label="Inspector sections">
      {([['properties', 'Properties'], ['materials', 'Materials'], ['checks', 'Review'], ['steps', 'Steps']] as const).map(([key, label]) => <button key={key} type="button" aria-pressed={panel === key} className={panel === key ? 'active' : ''} onClick={() => setPanel(key)}>{label}</button>)}
    </div>
    {panel === 'properties' ? <>
      <div className="inspector-section"><div className="panel-heading"><h2>{studio === 'paper' ? 'Model' : studio === 'book' ? 'Book setup' : 'Building surface'}</h2><span className="sample-dot-label">Sample</span></div>
        {studio === 'paper' ? <><SpecField label="Shape" value="Cube"/><SpecField label="Edge" value="100 mm"/><SpecField label="Paper" value="Card · 250 gsm"/><SpecField label="Sheet" value="A4 · portrait"/></>
          : studio === 'book' ? <><SpecField label="Finished size" value="A5"/><SpecField label="Printed pages" value="32"/><SpecField label="Binding" value="Saddle-stitch"/><SpecField label="Stock" value="Uncoated · sample"/></>
            : <><SpecField label="Surface" value="10 × 10 grid"/><SpecField label="Catalogue" value="Generic parts · sample"/><SpecField label="Rotation" value="Quarter turn"/><SpecField label="Color" value="Warm gray"/></>}
        <button className="panel-text-action" type="button" onClick={() => onNotice('Parameter editing is a visual prototype only.')}>Edit sample settings</button>
      </div>
      <div className="inspector-section inspector-section--finding"><div className="panel-heading"><h2>Review snapshot</h2><span className="finding-count">2</span></div><Finding severity="warning" title={reviewFindingLabels[studio].snapshot}/><Finding severity="info" title="Sample values only"/></div>
      <div className="inspector-bottom"><span>Nothing is being saved</span><button type="button" onClick={() => onNotice('This prototype does not connect to storage.')}>About this preview</button></div>
    </> : panel === 'materials' ? <MaterialsPanel studio={studio} /> : panel === 'checks' ? <ValidationPanel studio={studio} /> : <InstructionPanel studio={studio} />}
  </aside>;
}
function SpecField({ label, value }: { label: string; value: string }) { return <div className="spec-field"><span>{label}</span><strong>{value}</strong></div>; }
function Finding({ severity, title }: { severity: 'warning' | 'info'; title: string }) { return <div className={`finding finding--${severity}`}><span className="finding-marker" aria-hidden="true">{severity === 'warning' ? '!' : 'i'}</span><span><strong>{title}</strong><small>Sample finding · not calculated</small></span></div>; }

function MaterialsPanel({ studio }: { studio: Studio }) {
  const items = studio === 'brick' ? [['Warm gray brick', '24 required', 'Available: unknown'], ['Corner block', '8 required', 'Available: unknown'], ['Roof piece', '12 required', 'Available: unknown']] : studio === 'book' ? [['Cover stock', 'Estimate unavailable', 'Sample only'], ['Text sheets', 'Estimate unavailable', 'Sample only'], ['Staples', 'Estimate unavailable', 'Binding example']] : [['Card stock', 'Estimate unavailable', '250 gsm sample'], ['Sheet count', 'Not calculated', 'Sample only'], ['Glue tabs', 'Illustration only', 'Not estimated']];
  return <div className="inspector-section"><div className="panel-heading"><h2>{studio === 'brick' ? 'Parts list' : 'Materials'}</h2><span className="sample-dot-label">Sample</span></div><p className="panel-intro">{studio === 'brick' ? 'Quantities below are fixture text, not a parts calculation.' : 'No material estimate is being calculated in this prototype.'}</p><ul className="material-list">{items.map(([name, required, available]) => <li key={name}><span className="material-name">{name}</span><strong>{required}</strong><small>{available}</small></li>)}</ul></div>;
}
function ValidationPanel({ studio }: { studio: Studio }) { return <div className="inspector-section"><div className="panel-heading"><h2>Design review</h2><span className="finding-count">2</span></div><p className="panel-intro">These are example messages only. No design rules have run.</p><Finding severity="warning" title={reviewFindingLabels[studio].snapshot}/><Finding severity="info" title="Dimensions are sample values"/><div className="eligibility"><span className="eligibility-icon" aria-hidden="true">—</span><span><strong>Export unavailable</strong><small>This prototype cannot validate or create files.</small></span></div></div>; }
function InstructionPanel({ studio }: { studio: Studio }) { const steps = studio === 'paper' ? ['Print the sample net at actual size.', 'Cut around the solid outline.', 'Fold along the dashed guides.', 'Join tabs to close the form.'] : studio === 'book' ? ['Arrange the sample pages in order.', 'Nest folded sheets at the center.', 'Secure the fold using the selected example method.', 'Trim only after checking the finished size.'] : ['Lay out the sample base row.', 'Build the side walls from the example blocks.', 'Place the roof pieces last.', 'Check the fit by hand.']; return <div className="inspector-section"><div className="panel-heading"><h2>Build steps</h2><span className="sample-dot-label">Sample</span></div><p className="panel-intro">Illustrative copy only. Steps are not generated or mapped to the drawing.</p><ol className="step-list">{steps.map((step, index) => <li key={step}><span>{index + 1}</span><p>{step}</p></li>)}</ol></div>; }

function SecondaryScreen({ screen, studio, project, onNotice }: { screen: Screen; studio: Studio; project: Project; onNotice: (value: string) => void }) {
  const base = routeFor('workspace', project.id, studio);
  return <section className="secondary-screen">
    <div className="secondary-heading"><div><p className="eyebrow">{studioNames[studio]}</p><h2>{screen === 'materials' ? 'Materials & parts' : screen === 'validation' ? 'Design review' : screen === 'instructions' ? 'Construction instructions' : 'Export preview'}</h2><p>For <strong>{project.name}</strong> · sample content only</p></div><a href={base} className="button button--secondary">Return to workspace</a></div>
    {screen === 'materials' ? <MaterialsPage studio={studio} /> : screen === 'validation' ? <ValidationPage studio={studio} /> : screen === 'instructions' ? <InstructionsPage studio={studio} /> : <ExportPage studio={studio} onNotice={onNotice} />}
  </section>;
}
function MaterialsPage({ studio }: { studio: Studio }) { const rows = studio === 'brick' ? [['Basic brick, warm gray', '24', 'Unknown', 'Unknown'], ['Corner brick, warm gray', '8', 'Unknown', 'Unknown'], ['Roof tile, slate', '12', 'Unknown', 'Unknown']] : studio === 'book' ? [['Text stock', 'Not calculated', '—', '—'], ['Cover stock', 'Not calculated', '—', '—'], ['Saddle staples', 'Not calculated', '—', '—']] : [['Card stock', 'Not calculated', '—', '—'], ['Sheets', 'Not calculated', '—', '—'], ['Adhesive', 'Not estimated', '—', '—']]; return <div className="content-sheet"><p className="prototype-label">Sample list · not calculated</p><p className="content-intro">{studio === 'brick' ? 'Inventory values are deliberately unknown. The prototype does not treat an unknown quantity as zero.' : 'Material use depends on supported dimensions and stock settings. The prototype does not estimate quantities.'}</p><div className="table-scroll"><table><thead><tr><th scope="col">Item</th><th scope="col">Required</th><th scope="col">Available</th><th scope="col">Missing</th></tr></thead><tbody>{rows.map((row) => <tr key={row[0]}>{row.map((cell, index) => <td key={`${row[0]}-${index}`}>{cell}</td>)}</tr>)}</tbody></table></div></div>; }
function ValidationPage({ studio }: { studio: Studio }) { return <div className="content-sheet"><p className="prototype-label">Example findings · not calculated</p><p className="content-intro">No backend validation is connected. These rows demonstrate how findings and export eligibility will be presented.</p><div className="validation-list"><Finding severity="warning" title={reviewFindingLabels[studio].detail}/><Finding severity="info" title="Sample dimensions are not confirmed user inputs"/></div><div className="eligibility eligibility--wide"><span className="eligibility-icon" aria-hidden="true">—</span><span><strong>Export eligibility is unknown</strong><small>Validation is not implemented. No export can be generated from this prototype.</small></span></div></div>; }
function InstructionsPage({ studio }: { studio: Studio }) { const items = studio === 'paper' ? ['Review the printed net before cutting.', 'Cut on the solid outline.', 'Score and fold along dashed lines.', 'Join each numbered panel using its neighboring tab.'] : studio === 'book' ? ['Place printed sheets in page order.', 'Fold and nest the sheets.', 'Use the selected binding example to secure the center.', 'Check cover alignment before finishing.'] : ['Start with the base row shown in the example.', 'Add wall pieces one course at a time.', 'Leave the opening clear.', 'Place roof pieces after the walls.']; return <div className="content-sheet"><p className="prototype-label">Sample steps · not generated</p><p className="content-intro">These sample sentences are not tied to calculated geometry, pages, or component placements.</p><ol className="large-steps">{items.map((item, index) => <li key={item}><span className="step-index">{String(index + 1).padStart(2, '0')}</span><div><h3>{index === 0 ? 'Prepare' : index === items.length - 1 ? 'Finish' : 'Assemble'}</h3><p>{item}</p></div></li>)}</ol></div>; }
function ExportPage({ studio, onNotice }: { studio: Studio; onNotice: (value: string) => void }) { const formats = studio === 'brick' ? ['Staged instruction PDF', 'Parts list CSV'] : ['Printable template PDF', 'Sheet templates SVG', 'Construction guide PDF']; return <div className="export-layout"><div className="content-sheet export-sheet"><p className="prototype-label">Preview only</p><h3>Nothing will be downloaded</h3><p className="content-intro">This prototype does not validate designs or generate complete files. The real export must use the latest saved configuration.</p><ul className="format-list">{formats.map((format) => <li key={format}><span aria-hidden="true">▤</span><span>{format}</span><small>Unavailable</small></li>)}</ul><button type="button" className="button button--secondary" disabled title="Export generation is not implemented">Generate export unavailable</button><button type="button" className="text-button" onClick={() => onNotice('No file was generated.')}>Why can’t I export?</button></div><div className="export-preview-page" aria-label="Static document preview placeholder"><div className="preview-page-head"><span>MAKERVERSE</span><span>Sample preview</span></div><div className="preview-graphic" aria-hidden="true">{studio === 'paper' ? <div className="preview-net-mini"><i/><i/><i/><i/><i/></div> : studio === 'book' ? <div className="preview-book-mini"><i/><i/><i/><i/></div> : <div className="preview-brick-mini"><i/><i/><i/><i/><i/></div>}</div><div className="preview-page-line"/><div className="preview-page-line preview-page-line--short"/><span className="preview-watermark">NOT GENERATED</span></div></div>; }

export default App;
