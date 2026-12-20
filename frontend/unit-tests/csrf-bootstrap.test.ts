import { afterEach, describe, expect, it, vi } from 'vitest';
import { authClient } from '../src/api/authClient';

afterEach(() => vi.unstubAllGlobals());

describe('CSRF bootstrap coordination', () => {
  it('shares one anonymous bootstrap across concurrent mutations', async () => {
    let releaseBootstrap: ((response: Response) => void) | undefined;
    let bootstrapCalls = 0;
    const fetchMock = vi.fn(async (input: string | URL | Request) => {
      if (String(input) === '/api/v1/auth/csrf') {
        bootstrapCalls++;
        return new Promise<Response>((resolve) => { releaseBootstrap = resolve; });
      }
      return new Response(JSON.stringify({ ok: true }), { status: 200 });
    });
    vi.stubGlobal('fetch', fetchMock);
    const first = authClient.postAuthenticatedJson('/api/v1/book/calculations', {});
    const second = authClient.postAuthenticatedJson('/api/v1/brick/calculations', {});
    expect(bootstrapCalls).toBe(1);
    releaseBootstrap!(new Response(JSON.stringify({ csrfToken: 'a'.repeat(43) }), { status: 200 }));
    await Promise.all([first, second]);
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it('does not cache a bootstrap that completed after session invalidation', async () => {
    vi.resetModules();
    const { authClient: fresh } = await import('../src/api/authClient');
    let release: ((response: Response) => void) | undefined;
    let bootstraps = 0;
    vi.stubGlobal('fetch', vi.fn(async (input: string | URL | Request) => {
      const url = String(input);
      if (url === '/api/v1/auth/csrf') {
        bootstraps++;
        if (bootstraps === 1) return new Promise<Response>((resolve) => { release = resolve; });
        return new Response(JSON.stringify({ csrfToken: 'b'.repeat(43) }), { status: 200 });
      }
      if (url === '/api/v1/auth/session') return new Response(null, { status: 401 });
      return new Response(JSON.stringify({ ok: true }), { status: 200 });
    }));
    const stale = fresh.postAuthenticatedJson('/api/v1/book/calculations', {});
    const rejected = expect(stale).rejects.toMatchObject({ status: 403 });
    await expect(fresh.session()).resolves.toBeNull();
    release!(new Response(JSON.stringify({ csrfToken: 'a'.repeat(43) }), { status: 200 }));
    await rejected;
    await expect(fresh.postAuthenticatedJson('/api/v1/book/calculations', {})).resolves.toEqual({ ok: true });
    expect(bootstraps).toBe(2);
  });
});
