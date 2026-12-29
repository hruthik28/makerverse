import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

describe('authClient', () => {
  let authClient: typeof import('../src/api/authClient').authClient;
  let AuthApiError: typeof import('../src/api/authClient').AuthApiError;

  beforeEach(async () => {
    vi.resetModules();
    ({ authClient, AuthApiError } = await import('../src/api/authClient'));
  });
  afterEach(() => vi.unstubAllGlobals());

  it('bootstraps CSRF in memory and sends same-origin cookie credentials on registration', async () => {
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(JSON.stringify({ csrfToken: 'A'.repeat(43) }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ status: 'ACCEPTED', message: 'If this address can be registered, verification instructions will be sent.' }), { status: 202 }));
    vi.stubGlobal('fetch', fetchMock);

    await authClient.register('person@example.invalid', 'a long enough test password');
    expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/v1/auth/csrf', {
      headers: { Accept: 'application/json' }, credentials: 'same-origin', cache: 'no-store',
    });
    expect(fetchMock).toHaveBeenNthCalledWith(2, '/api/v1/auth/registrations', expect.objectContaining({
      method: 'POST', credentials: 'same-origin', cache: 'no-store',
      headers: { Accept: 'application/json', 'Content-Type': 'application/json', 'X-CSRF-TOKEN': 'A'.repeat(43) },
      body: JSON.stringify({ email: 'person@example.invalid', password: 'a long enough test password' }),
    }));
  });

  it('replaces CSRF in memory after authentication and uses it for logout', async () => {
    const oldToken = 'A'.repeat(43);
    const newToken = 'B'.repeat(43);
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(JSON.stringify({ csrfToken: oldToken }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ user: { id: 'u1', email: 'person@example.invalid' }, csrfToken: newToken }), { status: 200 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchMock);

    await authClient.login('person@example.invalid', 'long password');
    await authClient.logout();
    expect(fetchMock.mock.calls[2][1]?.headers).toMatchObject({ 'X-CSRF-TOKEN': newToken });
  });

  it('uses generic errors instead of server details and preserves non-enumerating acknowledgement behavior', async () => {
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(JSON.stringify({ csrfToken: 'C'.repeat(43) }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ status: 'ACCEPTED', message: 'If this address is associated with an account, reset instructions will be sent.' }), { status: 202 }));
    vi.stubGlobal('fetch', fetchMock);
    const result = await authClient.requestPasswordReset('private@example.invalid');
    expect(result).toEqual({ status: 'ACCEPTED', message: 'If this address is associated with an account, reset instructions will be sent.' });
    expect(JSON.stringify(result)).not.toContain('private@example.invalid');

    vi.resetModules();
    ({ authClient, AuthApiError } = await import('../src/api/authClient'));
    const errorFetch = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(JSON.stringify({ csrfToken: 'D'.repeat(43) }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ detail: 'database account diagnostic' }), { status: 401 }));
    vi.stubGlobal('fetch', errorFetch);
    const error = await authClient.login('person@example.invalid', 'wrong password').catch((reason: unknown) => reason);
    expect(error).toBeInstanceOf(AuthApiError);
    expect(error).toMatchObject({ status: 401, message: 'Email or password is incorrect.' });
    expect((error as Error).message).not.toContain('database account diagnostic');
  });

  it('treats only unauthorized session responses as signed out', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValueOnce(new Response(null, { status: 401 }));
    vi.stubGlobal('fetch', fetchMock);
    await expect(authClient.session()).resolves.toBeNull();
  });
  it('creates a guest session with CSRF and uses the rotated token to sign out', async () => {
    const guest = { id: 'guest-id', email: 'guest@example.invalid', guest: true };
    const fetchMock = vi.fn<typeof fetch>()
      .mockResolvedValueOnce(new Response(JSON.stringify({ csrfToken: 'A'.repeat(43) }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ user: guest, csrfToken: 'B'.repeat(43), guest: true }), { status: 200 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    vi.stubGlobal('fetch', fetchMock);
    await expect(authClient.guest()).resolves.toMatchObject({ user: guest });
    expect(fetchMock.mock.calls[1][0]).toBe('/api/v1/auth/guest');
    expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'POST', credentials: 'same-origin', headers: { 'X-CSRF-TOKEN': 'A'.repeat(43) } });
    await authClient.logout();
    expect(fetchMock.mock.calls[2][1]?.headers).toMatchObject({ 'X-CSRF-TOKEN': 'B'.repeat(43) });
  });

  it('preserves the server guest marker when restoring the session', async () => {
    const guest = { id: 'guest-id', email: 'guest@example.invalid', guest: true };
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValueOnce(new Response(JSON.stringify(guest), { status: 200 })));
    await expect(authClient.session()).resolves.toEqual(guest);
  });
});
