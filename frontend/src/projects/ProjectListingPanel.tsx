import { useEffect, useState } from 'react';
import { AuthApiError } from '../api/authClient';
import { createProjectShell, listProjects, projectCreateOperation, type PendingProjectCreate, type ProjectPage, type ProjectSort, type ProjectStudio } from '../api/projectListingClient';

const PAGE_SIZE = __MAKERVERSE_PROJECT_LIST_PAGE_SIZE__;
const studios: Record<ProjectStudio, { label: string; className: string; mark: string }> = {
  PAPER: { label: 'Paper Studio', className: 'paper', mark: '◇' },
  BOOK: { label: 'Book Studio', className: 'book', mark: '▤' },
  BRICK: { label: 'Brick Studio', className: 'brick', mark: '▦' },
};

function displayDate(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(value));
}

export default function ProjectListingPanel() {
  const [queryInput, setQueryInput] = useState('');
  const [query, setQuery] = useState('');
  const [studio, setStudio] = useState<ProjectStudio | null>(null);
  const [sort, setSort] = useState<ProjectSort>('updatedAt');
  const [pageIndex, setPageIndex] = useState(0);
  const [cursors, setCursors] = useState<Array<string | null>>([null]);
  const [page, setPage] = useState<ProjectPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<AuthApiError | null>(null);
  const [retry, setRetry] = useState(0);
  const [shellName, setShellName] = useState('');
  const [shellStudio, setShellStudio] = useState<ProjectStudio | ''>('');
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState<AuthApiError | null>(null);
  const [createdMessage, setCreatedMessage] = useState('');
  const [pendingCreate, setPendingCreate] = useState<PendingProjectCreate | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    let disposed = false;
    setLoading(true);
    setError(null);
    setPage(null);
    listProjects({ query, studio, sort, direction: sort === 'name' ? 'asc' : 'desc', limit: PAGE_SIZE,
      cursor: cursors[pageIndex] ?? null }, controller.signal)
      .then((result) => { if (!disposed) setPage(result); })
      .catch((reason: unknown) => {
        if (disposed || (reason instanceof DOMException && reason.name === 'AbortError')) return;
        setError(reason instanceof AuthApiError ? reason : new AuthApiError(0, 'Saved projects could not be loaded.'));
      })
      .finally(() => { if (!disposed) setLoading(false); });
    return () => { disposed = true; controller.abort(); };
  }, [query, studio, sort, pageIndex, cursors, retry]);

  function resetPage() {
    setPageIndex(0);
    setCursors([null]);
  }

  function search(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setQuery(queryInput.trim());
    resetPage();
  }

  function nextPage() {
    if (!page?.nextCursor) return;
    const nextIndex = pageIndex + 1;
    setCursors((current) => current[nextIndex] ? current : [...current.slice(0, nextIndex), page.nextCursor]);
    setPageIndex(nextIndex);
  }

  function previousPage() {
    if (pageIndex === 0) return;
    setPageIndex((current) => current - 1);
  }

  async function createShell(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const name = shellName.trim().normalize('NFC');
    if (!name || !shellStudio || creating) return;
    setCreating(true);
    setCreateError(null);
    setCreatedMessage('');
    const operation = projectCreateOperation(pendingCreate, name, shellStudio);
    setPendingCreate(operation);
    try {
      await createProjectShell(name, shellStudio, operation.operationId);
      setPendingCreate(null);
      setShellName('');
      setCreatedMessage('Project shell created. No studio design was started.');
      resetPage();
      setRetry((current) => current + 1);
    } catch (reason) {
      setCreateError(reason instanceof AuthApiError
        ? reason : new AuthApiError(0, 'The project shell could not be created. Try again shortly.'));
    } finally { setCreating(false); }
  }

  return <>
    {__MAKERVERSE_PERSISTENT_ACCEPTANCE_UI__ && <div className="dashboard-actions">
      <a className="button button--primary" href="#/paper-calculation">New Paper</a>
      <a className="button button--primary" href="#/book-calculation">New Book</a>
      <a className="button button--primary" href="#/brick-calculation">New Brick</a>
    </div>}
    {!__MAKERVERSE_PERSISTENT_ACCEPTANCE_UI__ && <form className="project-shell-form" onSubmit={createShell} aria-label="Create project shell">
      <div className="project-shell-form__fields">
        <label className="filter-control" htmlFor="project-shell-name"><span>Project name</span>
          <input id="project-shell-name" name="name" value={shellName} maxLength={120} required autoComplete="off"
            aria-invalid={Boolean(createError?.fieldErrors['/name'])}
            aria-describedby={createError?.fieldErrors['/name'] ? 'project-shell-name-error' : undefined}
            onChange={(event) => setShellName(event.target.value)} />
        </label>
        <label className="filter-control" htmlFor="project-shell-studio"><span>Studio</span>
          <select id="project-shell-studio" name="studio" value={shellStudio} required
            aria-invalid={Boolean(createError?.fieldErrors['/studio'])}
            onChange={(event) => setShellStudio(event.target.value as ProjectStudio | '')}>
            <option value="">Choose a studio</option><option value="PAPER">Paper</option>
            <option value="BOOK">Book</option><option value="BRICK">Brick</option>
          </select>
        </label>
        <button className="button button--primary" type="submit" disabled={creating || !shellName.trim() || !shellStudio}>
          {creating ? 'Creating…' : 'Create project shell'}
        </button>
      </div>
      <p className="project-shell-note">Creates project metadata only. It does not start a studio or create a design.</p>
      {creating && <p role="status" aria-live="polite">Creating project shell…</p>}
      {createdMessage && <p className="project-shell-success" role="status" aria-live="polite">{createdMessage}</p>}
      {createError && <div role="alert" className="project-shell-error">
        {createError.status === 401 ? <><p>Your session expired. Sign in again.</p><a href="#/auth">Sign in</a></>
          : <p>{createError.message}</p>}
        {createError.fieldErrors['/name'] && <p id="project-shell-name-error">Enter a project name of 1 to 120 characters.</p>}
        {createError.fieldErrors['/studio'] && <p>Choose a supported studio.</p>}
      </div>}
    </form>}
    <section className="project-tools" aria-label="Saved project list controls">
      <form className="live-list-search" onSubmit={search}>
        <label className="search-control"><span className="search-icon" aria-hidden="true">⌕</span><span className="visually-hidden">Search saved projects by name</span>
          <input type="search" name="savedProjectSearch" autoComplete="off" placeholder="Search saved projects…" value={queryInput} onChange={(event) => setQueryInput(event.target.value)} />
        </label>
        <button className="button button--secondary" type="submit">Search</button>
      </form>
      <div className="filter-control"><label htmlFor="saved-studio-filter">Studio</label>
        <select id="saved-studio-filter" value={studio ?? ''} onChange={(event) => { setStudio((event.target.value || null) as ProjectStudio | null); resetPage(); }}>
          <option value="">All studios</option><option value="PAPER">Paper</option><option value="BOOK">Book</option><option value="BRICK">Brick</option>
        </select>
      </div>
      <div className="filter-control"><label htmlFor="saved-sort-projects">Sort by</label>
        <select id="saved-sort-projects" value={sort} onChange={(event) => { setSort(event.target.value as ProjectSort); resetPage(); }}>
          <option value="updatedAt">Last edited</option><option value="createdAt">Newest created</option><option value="name">Project name</option>
        </select>
      </div>
    </section>

    {loading && <p className="listing-message" role="status" aria-live="polite">Loading saved projects…</p>}
    {!loading && error?.status === 401 && <div className="empty-state" role="alert">
      <h2>Your session expired</h2><p>Sign in again to view your saved projects.</p><a className="button button--primary" href="#/auth">Sign in again</a>
    </div>}
    {!loading && error && error.status !== 401 && <div className="empty-state" role="alert">
      <h2>Saved projects could not be loaded</h2><p>The request failed. Try again shortly.</p>
      <button className="button button--secondary" type="button" onClick={() => setRetry((current) => current + 1)}>Retry</button>
    </div>}
    {!loading && !error && page?.items.length === 0 && <div className="empty-state">
      <span className="empty-mark" aria-hidden="true">⌕</span><h2>{query || studio ? 'No projects match' : 'No saved projects yet'}</h2>
      <p>{query || studio ? 'Try another search or studio filter.' : 'Saved project metadata will appear here.'}</p>
    </div>}
    {!loading && !error && page && page.items.length > 0 && <>
      <div className="list-heading live-list-heading" aria-hidden="true"><span>Project</span><span>Studio</span><span>Last edited</span><span>Revision</span></div>
      <ul className="project-list" aria-label="Saved projects">
        {page.items.map((project) => {
          const meta = studios[project.studio];
          return <li className="project-row live-project-row" key={project.id} data-project-id={project.id}>
            <div className={`project-stamp project-stamp--${meta.className}`} aria-hidden="true"><span>{meta.mark}</span></div>
            <div className="project-row-main"><a className="project-name project-detail-link" href={`#/projects/${project.id}?mode=live`}>{project.name}</a><span className="project-subtitle">{project.currentVersion === 0 ? 'Project shell · not started' : 'Saved project metadata'}</span></div>
            <span className={`project-studio project-studio--${meta.className}`}>{meta.label}</span>
            <time className="project-date" dateTime={project.updatedAt}>{displayDate(project.updatedAt)}</time>
            <span className="project-version">{project.currentVersion === 0 ? 'Not started' : `Revision ${project.currentVersion}`}</span>
            {__MAKERVERSE_PERSISTENT_ACCEPTANCE_UI__ && project.currentVersion > 0 &&
              <a className="button button--secondary project-open-studio" href={`#/${project.studio.toLowerCase()}-calculation?projectId=${project.id}&revision=${project.currentVersion}`}>Open studio</a>}
          </li>;
        })}
      </ul>
      <nav className="listing-pagination" aria-label="Saved project pages">
        <button className="button button--secondary" type="button" onClick={previousPage} disabled={pageIndex === 0}>Previous</button>
        <span aria-live="polite">Page {pageIndex + 1}</span>
        <button className="button button--secondary" type="button" onClick={nextPage} disabled={!page.nextCursor}>Next</button>
      </nav>
    </>}
  </>;
}
