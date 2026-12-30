export function StudioHeader({ studio }: { studio: 'Paper' | 'Book' | 'Brick' }) {
  return <header className="studio-topbar">
    <a className="brand" href="#/projects" aria-label="MAKERVERSE projects">
      <span className="brand-mark" aria-hidden="true"><span /><span /><span /></span>
      <span className="brand-word">makerverse</span>
    </a>
    <nav className="studio-breadcrumb" aria-label="Workspace location">
      <a href="#/projects">Projects</a><span aria-hidden="true">/</span><span aria-current="page">{studio} Studio</span>
    </nav>
    <a className="studio-account" href="#/auth">Account</a>
  </header>;
}
