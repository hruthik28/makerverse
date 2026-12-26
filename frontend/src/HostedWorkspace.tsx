export default function HostedWorkspace() {
  return <div className="app-frame">
    <a className="skip-link" href="#main-content">Skip to main content</a>
    <header className="topbar">
      <a className="brand" href="#/projects" aria-label="MAKERVERSE home">
        <span className="brand-mark" aria-hidden="true"><span /><span /><span /></span>
        <span className="brand-word">makerverse</span>
      </a>
      <div className="topbar-actions"><a className="button button--secondary" href="#/auth">Account</a></div>
    </header>
    <main id="main-content" className="dashboard-main" tabIndex={-1}>
      <div className="page-heading"><div><p className="eyebrow">Workspace</p>
        <h1>MAKERVERSE studios</h1>
        <p className="lede">Sign in to calculate book layouts and explore digital brick designs.</p>
      </div></div>
      <div className="hosted-studios">
        <section><h2>Book Studio</h2><p>Calculate signatures, sheet fit and page layouts for a small book.</p>
          <a className="button button--primary" href="#/book-calculation">Open Book calculation</a></section>
        <section><h2>Brick Studio</h2><p>Arrange catalogue parts and check digital connections and inventory.</p>
          <a className="button button--primary" href="#/brick-calculation">Open Brick calculation</a></section>
        <section><h2>Paper Studio</h2><p>Paper runtime is not available in this environment.</p></section>
      </div>
      <p className="prototype-note">This acceptance workspace runs temporary calculations. Project saving and exports are not enabled.</p>
    </main>
  </div>;
}
