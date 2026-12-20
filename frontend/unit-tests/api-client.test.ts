import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, getHealth } from '../src/api/client';

describe('getHealth', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('requests the same-origin health route and returns its typed status', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(
      JSON.stringify({ status: 'ok', database: 'connected' }),
      { status: 200, headers: { 'Content-Type': 'application/json' } },
    ));
    vi.stubGlobal('fetch', fetchMock);

    await expect(getHealth()).resolves.toEqual({ status: 'ok', database: 'connected' });
    expect(fetchMock).toHaveBeenCalledWith('/api/v1/health', {
      headers: { Accept: 'application/json' },
      credentials: 'same-origin',
      signal: undefined,
    });
  });

  it('maps an HTTP failure to a safe ApiError without exposing server details', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(
      JSON.stringify({ detail: 'private database diagnostic' }),
      { status: 503, headers: { 'Content-Type': 'application/problem+json' } },
    ));
    vi.stubGlobal('fetch', fetchMock);

    const error = await getHealth().catch((reason: unknown) => reason);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      name: 'ApiError',
      status: 503,
      message: 'The application service could not complete the request.',
    });
    expect((error as Error).message).not.toContain('private database diagnostic');
  });

  it('rejects an unexpected successful payload with a safe response error', async () => {
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(new Response(
      JSON.stringify({ status: 'ok', database: 'offline detail' }),
      { status: 200, headers: { 'Content-Type': 'application/json' } },
    ));
    vi.stubGlobal('fetch', fetchMock);

    const error = await getHealth().catch((reason: unknown) => reason);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 200,
      message: 'The application service returned an unexpected response.',
    });
    expect((error as Error).message).not.toContain('offline detail');
  });
});
