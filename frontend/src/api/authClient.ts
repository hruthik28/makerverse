export type AuthUser = { id: string; email: string; guest?: boolean };
export type AuthAcknowledgement = { status: 'ACCEPTED'; message: string };
export type AuthSession = { user: AuthUser; csrfToken: string };

export class AuthApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Readonly<Record<string, string>>;
  readonly code?: string;
  constructor(status: number, message: string, fieldErrors: Readonly<Record<string, string>> = {}, code?: string) {
    super(message);
    this.name = 'AuthApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
    this.code = code;
  }
}

let csrfToken: string | null = null;
let csrfBootstrap: Promise<string> | null = null;
let csrfGeneration = 0;

function setCsrfToken(token: string | null) {
  csrfGeneration++;
  csrfToken = token;
  csrfBootstrap = null;
}

function safeMessage(status: number) {
  if (status === 401) return 'Email or password is incorrect.';
  if (status === 403) return 'Your security check expired. Reload this page and try again.';
  if (status === 429) return 'Too many attempts. Wait a little before trying again.';
  if (status === 400) return 'Check the information and try again.';
  return 'The request could not be completed. Try again shortly.';
}

async function requestJson<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(`/api/v1/auth/${path}`, {
    ...init,
    credentials: 'same-origin',
    cache: 'no-store',
    headers: { Accept: 'application/json', ...(init.body ? { 'Content-Type': 'application/json' } : {}), ...init.headers },
  });
  if (!response.ok) {
    // A protected session endpoint can invalidate the cached CSRF value along
    // with the user's local authenticated state. The next sign-in bootstraps a
    // fresh anonymous token instead of replaying a revoked session token.
    if (response.status === 401 && ['session', 'logout', 'password/change'].includes(path)) setCsrfToken(null);
    throw new AuthApiError(response.status, safeMessage(response.status));
  }
  if (response.status === 204) return undefined as T;
  try {
    return await response.json() as T;
  } catch {
    throw new AuthApiError(response.status, 'The application returned an unexpected response.');
  }
}

async function getCsrfToken() {
  if (csrfToken) return csrfToken;
  if (csrfBootstrap) return csrfBootstrap;
  const generation = csrfGeneration;
  const pending = fetchCsrfToken().then((token) => {
    if (generation !== csrfGeneration) {
      throw new AuthApiError(403, 'Your security check expired. Reload this page and try again.');
    }
    csrfToken = token;
    return token;
  }).finally(() => {
    if (csrfBootstrap === pending) csrfBootstrap = null;
  });
  csrfBootstrap = pending;
  return pending;
}

async function fetchCsrfToken() {
  const response = await fetch('/api/v1/auth/csrf', {
    headers: { Accept: 'application/json' }, credentials: 'same-origin', cache: 'no-store',
  });
  if (!response.ok) throw new AuthApiError(response.status, safeMessage(response.status));
  let body: unknown;
  try { body = await response.json(); } catch { throw new AuthApiError(response.status, 'The application returned an unexpected response.'); }
  if (typeof body !== 'object' || body === null || !('csrfToken' in body)
    || typeof body.csrfToken !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(body.csrfToken)) {
    throw new AuthApiError(response.status, 'The application returned an unexpected response.');
  }
  return body.csrfToken;
}

async function postAuthenticatedJson<T>(path: string, body: unknown, mutationNotAfter?: string): Promise<T> {
  if (!path.startsWith('/api/v1/') || path.startsWith('//')) {
    throw new AuthApiError(0, 'The request could not be completed. Try again shortly.');
  }
  const token = await getCsrfToken();
  const response = await fetch(path, {
    method: 'POST', credentials: 'same-origin', cache: 'no-store',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json', 'X-CSRF-TOKEN': token,
      ...(mutationNotAfter ? { 'Mutation-Not-After': mutationNotAfter } : {}) },
    body: JSON.stringify(body),
  });
  if (response.status === 401) setCsrfToken(null);
  if (!response.ok) {
    let fieldErrors: Record<string, string> = {};
    let code: string | undefined;
    {
      try {
        const problem: unknown = await response.json();
        if (typeof problem === 'object' && problem !== null && 'code' in problem && typeof problem.code === 'string') code = problem.code;
        if (response.status === 400 && typeof problem === 'object' && problem !== null && 'fieldErrors' in problem
          && Array.isArray(problem.fieldErrors)) {
          fieldErrors = Object.fromEntries(problem.fieldErrors.flatMap((item) =>
            typeof item === 'object' && item !== null && 'field' in item && typeof item.field === 'string'
              ? [[item.field, 'Enter a valid value.']] : []));
        }
      } catch { /* Keep the bounded public message when the error body is malformed. */ }
    }
    const message = response.status === 401 ? 'Your session expired. Sign in again.' : safeMessage(response.status);
    throw new AuthApiError(response.status, message, fieldErrors, code);
  }
  try { return await response.json() as T; }
  catch { throw new AuthApiError(response.status, 'The application returned an unexpected response.'); }
}

async function patchAuthenticatedJson<T>(path: string, body: unknown): Promise<T> {
  if (!path.startsWith('/api/v1/') || path.startsWith('//')) {
    throw new AuthApiError(0, 'The request could not be completed. Try again shortly.');
  }
  const token = await getCsrfToken();
  const response = await fetch(path, {
    method: 'PATCH', credentials: 'same-origin', cache: 'no-store',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json', 'X-CSRF-TOKEN': token },
    body: JSON.stringify(body),
  });
  if (response.status === 401) setCsrfToken(null);
  if (!response.ok) {
    const fieldErrors: Record<string, string> = {};
    if (response.status === 400) {
      try {
        const problem: unknown = await response.json();
        if (typeof problem === 'object' && problem !== null && 'fieldErrors' in problem
          && Array.isArray(problem.fieldErrors)) {
          for (const item of problem.fieldErrors) {
            if (typeof item === 'object' && item !== null && 'field' in item && typeof item.field === 'string') {
              fieldErrors[item.field] = 'Enter a valid value.';
            }
          }
        }
      } catch { /* Keep the bounded public message when the error body is malformed. */ }
    }
    const message = response.status === 401 ? 'Your session expired. Sign in again.'
      : response.status === 409 ? 'The project metadata changed. Reload it before trying again.'
        : safeMessage(response.status);
    throw new AuthApiError(response.status, message, fieldErrors);
  }
  try { return await response.json() as T; }
  catch { throw new AuthApiError(response.status, 'The application returned an unexpected response.'); }
}

async function deleteAuthenticated(path: string): Promise<void> {
  if (!path.startsWith('/api/v1/') || path.startsWith('//')) {
    throw new AuthApiError(0, 'The request could not be completed. Try again shortly.');
  }
  const token = await getCsrfToken();
  const response = await fetch(path, {
    method: 'DELETE', credentials: 'same-origin', cache: 'no-store',
    headers: { Accept: 'application/json', 'X-CSRF-TOKEN': token },
  });
  if (response.status === 401) setCsrfToken(null);
  if (!response.ok) throw new AuthApiError(response.status, safeMessage(response.status));
}

async function getAuthenticatedJson<T>(path: string, signal?: AbortSignal): Promise<T> {
  if (!path.startsWith('/api/v1/') || path.startsWith('//')) {
    throw new AuthApiError(0, 'The request could not be completed. Try again shortly.');
  }
  const response = await fetch(path, {
    method: 'GET', credentials: 'same-origin', cache: 'no-store', signal,
    headers: { Accept: 'application/json' },
  });
  if (!response.ok) {
    if (response.status === 401) setCsrfToken(null);
    let message = response.status === 401 ? 'Your session expired. Sign in again.' : safeMessage(response.status);
    try {
      const problem: unknown = await response.json();
      if (typeof problem === 'object' && problem !== null && 'code' in problem) {
        if (problem.code === 'CATALOGUE_RELEASE_UNAVAILABLE') {
          message = 'This saved Brick catalogue release is unavailable or could not be verified.';
        } else if (problem.code === 'REVISION_INTEGRITY_FAILURE') {
          message = 'This saved Brick revision failed integrity verification and cannot be reopened.';
        }
      }
    } catch { /* Keep the generic safe message for malformed problems. */ }
    throw new AuthApiError(response.status, message);
  }
  try { return await response.json() as T; }
  catch { throw new AuthApiError(response.status, 'The application returned an unexpected response.'); }
}

async function postAuthenticatedFile(path: string, body: unknown): Promise<Blob> {
  if (!path.startsWith('/api/v1/') || path.startsWith('//')) {
    throw new AuthApiError(0, 'The request could not be completed. Try again shortly.');
  }
  const token = await getCsrfToken();
  const response = await fetch(path, {
    method: 'POST', credentials: 'same-origin', cache: 'no-store',
    headers: { Accept: '*/*', 'Content-Type': 'application/json', 'X-CSRF-TOKEN': token },
    body: JSON.stringify(body),
  });
  if (response.status === 401) setCsrfToken(null);
  if (!response.ok) {
    const fieldErrors: Record<string, string> = {};
    if (response.status === 400) {
      try {
        const problem: unknown = await response.json();
        if (typeof problem === 'object' && problem !== null && 'fieldErrors' in problem
          && Array.isArray(problem.fieldErrors)) {
          for (const item of problem.fieldErrors) {
            if (typeof item === 'object' && item !== null && 'field' in item && typeof item.field === 'string') {
              fieldErrors[item.field] = 'Enter a valid value.';
            }
          }
        }
      } catch { /* Keep safe bounded errors if the problem body is malformed. */ }
    }
    throw new AuthApiError(response.status,
      response.status === 401 ? 'Your session expired. Sign in again.' : safeMessage(response.status), fieldErrors);
  }
  return response.blob();
}

async function post<T>(path: string, body?: unknown): Promise<T> {
  const token = await getCsrfToken();
  const result = await requestJson<T>(path, {
    method: 'POST',
    headers: { 'X-CSRF-TOKEN': token },
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  });
  if (path === 'logout' || path === 'password/resets') setCsrfToken(null);
  if (path === 'registrations' || path === 'registrations/resend' || path === 'password/reset-requests') {
    if (typeof result !== 'object' || result === null || !('status' in result) || result.status !== 'ACCEPTED'
      || !('message' in result) || typeof result.message !== 'string') {
      throw new AuthApiError(200, 'The application returned an unexpected response.');
    }
    const message = path === 'password/reset-requests'
      ? 'If this address is associated with an account, reset instructions will be sent.'
      : 'If this address can be registered, verification instructions will be sent.';
    return { status: 'ACCEPTED', message } as T;
  }
  if (path === 'login' || path === 'guest' || path === 'registrations/verify' || path === 'password/change') {
    if (typeof result !== 'object' || result === null || !('user' in result) || !('csrfToken' in result)
      || typeof result.csrfToken !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(result.csrfToken)
      || typeof result.user !== 'object' || result.user === null || !('id' in result.user) || !('email' in result.user)
      || typeof result.user.id !== 'string' || typeof result.user.email !== 'string') {
      throw new AuthApiError(200, 'The application returned an unexpected response.');
    }
    setCsrfToken(result.csrfToken);
  }
  return result;
}

export const authClient = {
  register: (email: string, password: string) => post<AuthAcknowledgement>('registrations', { email, password }),
  resendVerification: (email: string) => post<AuthAcknowledgement>('registrations/resend', { email }),
  verifyRegistration: (token: string) => post<AuthSession>('registrations/verify', { token }),
  guest: () => post<AuthSession>('guest'),
  login: (email: string, password: string) => post<AuthSession>('login', { email, password }),
  session: async (): Promise<AuthUser | null> => {
    try {
      const user: unknown = await requestJson<unknown>('session');
      if (typeof user !== 'object' || user === null || !('id' in user) || !('email' in user)
        || typeof user.id !== 'string' || typeof user.email !== 'string') {
        throw new AuthApiError(200, 'The application returned an unexpected response.');
      }
      return { id: user.id, email: user.email, ...('guest' in user && user.guest === true ? { guest: true } : {}) };
    }
    catch (error) { if (error instanceof AuthApiError && error.status === 401) return null; throw error; }
  },
  postAuthenticatedJson,
  patchAuthenticatedJson,
  deleteAuthenticated,
  getAuthenticatedJson,
  postAuthenticatedFile,
  logout: () => post<void>('logout'),
  requestPasswordReset: (email: string) => post<AuthAcknowledgement>('password/reset-requests', { email }),
  completePasswordReset: (token: string, newPassword: string) => post<void>('password/resets', { token, newPassword }),
  changePassword: (currentPassword: string, newPassword: string) => post<AuthSession>('password/change', { currentPassword, newPassword }),
};
