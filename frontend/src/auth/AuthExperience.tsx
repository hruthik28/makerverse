import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { AuthApiError, authClient } from '../api/authClient';
import type { AuthUser } from '../api/authClient';
import { useAppSession } from './AppSession';
import './auth.css';

type View = 'login' | 'register' | 'reset-request' | 'verify' | 'reset' | 'password-change' | 'account';

function readEmailToken() {
  const hash = window.location.hash;
  const route = hash.slice(1);
  const queryAt = route.indexOf('?');
  const params = queryAt < 0 ? new URLSearchParams() : new URLSearchParams(route.slice(queryAt + 1));
  const token = params.get('token') ?? '';
  return { token, view: route.startsWith('/verify-email') ? 'verify' as View : route.startsWith('/reset-password') ? 'reset' as View : 'login' as View };
}

export default function AuthExperience() {
  const appSession = useAppSession();
  const [initial] = useState(readEmailToken);
  const [view, setView] = useState<View>(initial.view);
  const [email, setEmail] = useState('');
  const [user, setUser] = useState<AuthUser | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [recoveryToken] = useState(initial.token);

  useEffect(() => {
    // Keep initialization pure so development and strict rendering can safely repeat it.
    // Remove one-time tokens from the address bar after the initial render.
    const route = window.location.hash.split('?')[0];
    if (window.location.hash.includes('?') && (route === '#/verify-email' || route === '#/reset-password')) {
      window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}${route}`);
    }
  }, []);

  useEffect(() => {
    if (appSession.user) {
      setUser(appSession.user);
      if (initial.view === 'login' || (initial.view === 'verify' && !initial.token)) setView('account');
    } else if (appSession.status === 'unavailable') {
      setNotice('Session status could not be checked. You can still try signing in.');
    }
  }, [appSession.user, appSession.status, initial.view, initial.token]);

  async function runAction(action: () => Promise<void>) {
    if (busy) return;
    setBusy(true); setError(''); setNotice('');
    try { await action(); }
    catch (reason) {
      if (user && reason instanceof AuthApiError && reason.status === 401) {
        setUser(null);
        setView('login');
        setError('');
        setNotice('Your session expired or is no longer valid. Sign in again.');
      } else {
        setError(reason instanceof Error ? reason.message : 'The request could not be completed. Try again shortly.');
      }
    }
    finally { setBusy(false); }
  }

  function submit(event: FormEvent<HTMLFormElement>, action: () => Promise<void>) {
    event.preventDefault();
    void runAction(action);
  }

  function switchView(next: View) { setError(''); setNotice(''); setView(next); }

  return (
    <div className="auth-page">
      <a className="skip-link" href="#/auth" onClick={(event) => { event.preventDefault(); document.getElementById('auth-main')?.focus(); }}>Skip to main content</a>
      <header className="auth-header"><a className="auth-brand" href="#/projects" aria-label="MAKERVERSE project preview"><span aria-hidden="true">◇</span> makerverse</a><span>Account</span></header>
      <main id="auth-main" className="auth-main" tabIndex={-1}>
        <section className="auth-card" aria-labelledby="auth-title">
          <p className="auth-eyebrow">MAKERVERSE account</p>
          <h1 id="auth-title">{view === 'register' ? 'Create your account' : view === 'reset-request' ? 'Reset your password' : view === 'verify' ? 'Verify your email' : view === 'reset' ? 'Choose a new password' : view === 'password-change' ? 'Change your password' : view === 'account' ? 'Your account' : 'Welcome back'}</h1>
          <p className="auth-intro">{view === 'account' ? 'Manage your MAKERVERSE account and session.' : 'Sign in once to use your MAKERVERSE account across the workshop.'}</p>

          {notice && <p className="auth-message auth-message--notice" role="status" aria-live="polite">{notice}</p>}
          {error && <p className="auth-message auth-message--error" role="alert" aria-live="polite">{error}</p>}

          {view === 'account' && user && <div className="auth-account"><p>Signed in as</p><strong>{user.email}</strong><a className="auth-submit auth-action-link" href="#/projects">Open workshop</a><a className="auth-submit auth-action-link" href="#/book-calculation">Calculate a Book</a><a className="auth-submit auth-action-link" href="#/brick-calculation">Calculate a Brick design</a><button className="auth-submit" type="button" onClick={() => switchView('password-change')}>Change password</button><button className="auth-submit" type="button" disabled={busy} onClick={() => void runAction(async () => { await authClient.logout(); await appSession.refresh(); setUser(null); switchView('login'); setNotice('You have signed out.'); })}>{busy ? 'Signing out…' : 'Sign out'}</button></div>}

          {view === 'login' && <form onSubmit={(event) => void submit(event, async () => { const result = await authClient.login(email, (event.currentTarget.elements.namedItem('password') as HTMLInputElement).value); setUser(result.user); await appSession.refresh(); setView('account'); })}>
            <label htmlFor="auth-email">Email address</label><input id="auth-email" name="email" type="email" autoComplete="username" spellCheck={false} required maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} />
            <label htmlFor="auth-password">Password</label><input id="auth-password" name="password" type="password" autoComplete="current-password" required maxLength={1024} />
            <button className="auth-submit" type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
            {appSession.status === 'guest' ? <div className="auth-guest"><a className="auth-submit auth-action-link auth-guest-button" href="#/projects">Return to guest workspace</a><button type="button" onClick={appSession.endGuest}>End guest browsing</button></div> : <div className="auth-guest"><button type="button" className="auth-submit auth-action-link auth-guest-button" disabled={appSession.status === 'checking' || appSession.status === 'account'} onClick={() => { appSession.startGuest(); window.location.hash = '#/projects'; }}>Explore as guest</button><p>Browse without an account. Guest browsing lasts for this tab session.</p></div>}
            <div className="auth-links"><button type="button" onClick={() => switchView('register')}>Create an account</button><button type="button" onClick={() => switchView('reset-request')}>Forgot password?</button><button type="button" onClick={() => switchView('verify')}>Resend verification</button></div>
          </form>}

          {view === 'register' && <form onSubmit={(event) => void submit(event, async () => { await authClient.register(email, (event.currentTarget.elements.namedItem('password') as HTMLInputElement).value); setNotice('If this address can be registered, verification instructions will be sent. Check your email to continue.'); setView('login'); })}>
            <label htmlFor="auth-email">Email address</label><input id="auth-email" name="email" type="email" autoComplete="email" spellCheck={false} required maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} />
            <label htmlFor="auth-password">Password</label><input id="auth-password" name="password" type="password" autoComplete="new-password" required maxLength={1024} aria-describedby="password-help" /><p id="password-help" className="auth-help">Use 15–128 characters. Avoid a password you use elsewhere.</p>
            <button className="auth-submit" type="submit" disabled={busy}>{busy ? 'Creating account…' : 'Create account'}</button><div className="auth-links"><button type="button" onClick={() => switchView('login')}>Back to sign in</button></div>
          </form>}

          {view === 'reset-request' && <form onSubmit={(event) => void submit(event, async () => { await authClient.requestPasswordReset(email); setNotice('If this address is associated with an account, reset instructions will be sent.'); })}>
            <label htmlFor="auth-email">Email address</label><input id="auth-email" name="email" type="email" autoComplete="email" spellCheck={false} required maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} />
            <button className="auth-submit" type="submit" disabled={busy}>{busy ? 'Sending request…' : 'Send reset instructions'}</button><div className="auth-links"><button type="button" onClick={() => switchView('login')}>Back to sign in</button></div>
          </form>}

          {view === 'verify' && <div className="auth-account"><p>{recoveryToken ? 'Confirm your email address to finish creating your account.' : 'Open the one-time verification link sent to your email.'}</p>{recoveryToken ? <button className="auth-submit" type="button" disabled={busy} onClick={(event) => void submit(event as unknown as FormEvent<HTMLFormElement>, async () => { const result = await authClient.verifyRegistration(recoveryToken); setUser(result.user); await appSession.refresh(); setView('account'); setNotice('Your email is verified and you are signed in.'); })}>{busy ? 'Verifying…' : 'Verify email'}</button> : <form onSubmit={(event) => void submit(event, async () => { await authClient.resendVerification(email); setNotice('If this address can be verified, new instructions will be sent.'); })}><label htmlFor="auth-email">Email address</label><input id="auth-email" name="email" type="email" autoComplete="email" spellCheck={false} required maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} /><button className="auth-submit" type="submit" disabled={busy}>{busy ? 'Sending…' : 'Resend verification email'}</button></form>}</div>}

          {view === 'reset' && <form onSubmit={(event) => void submit(event, async () => { const token = recoveryToken || (event.currentTarget.elements.namedItem('token') as HTMLInputElement).value; await authClient.completePasswordReset(token, (event.currentTarget.elements.namedItem('newPassword') as HTMLInputElement).value); setView('login'); setNotice('Your password has been changed. Sign in with your new password.'); })}>
            {!recoveryToken && <><label htmlFor="reset-token">Reset code</label><input id="reset-token" name="token" autoComplete="one-time-code" required maxLength={43} /><p className="auth-help">Use the code from your password-reset email.</p></>}
            <label htmlFor="reset-password">New password</label><input id="reset-password" name="newPassword" type="password" autoComplete="new-password" required maxLength={1024} aria-describedby="password-help" /><p id="password-help" className="auth-help">Use 15–128 characters.</p>
            <button className="auth-submit" type="submit" disabled={busy}>{busy ? 'Updating password…' : 'Set new password'}</button>
          </form>}

          {view === 'password-change' && <form onSubmit={(event) => void submit(event, async () => { const result = await authClient.changePassword((event.currentTarget.elements.namedItem('currentPassword') as HTMLInputElement).value, (event.currentTarget.elements.namedItem('newPassword') as HTMLInputElement).value); setUser(result.user); setView('account'); setNotice('Your password has been changed and your session was refreshed.'); })}>
            <label htmlFor="current-password">Current password</label><input id="current-password" name="currentPassword" type="password" autoComplete="current-password" required maxLength={1024} />
            <label htmlFor="new-password">New password</label><input id="new-password" name="newPassword" type="password" autoComplete="new-password" required maxLength={1024} aria-describedby="change-password-help" /><p className="auth-help" id="change-password-help">Use 15–128 characters.</p>
            <button className="auth-submit" type="submit" disabled={busy}>{busy ? 'Updating password…' : 'Update password'}</button>
          </form>}

          {view !== 'account' && view !== 'login' && <div className="auth-footer"><button type="button" onClick={() => switchView('login')}>Return to sign in</button></div>}
          <a className="auth-back" href="#/projects">Back to project preview</a>
        </section>
      </main>
      <footer className="auth-footnote">Your account session applies across MAKERVERSE.</footer>
    </div>
  );
}
