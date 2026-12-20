export type HealthStatus = { status: 'ok'; database: 'connected' };

export class ApiError extends Error {
  readonly status: number;
  constructor(status: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

export async function getHealth(signal?: AbortSignal): Promise<HealthStatus> {
  const response = await fetch('/api/v1/health', {
    headers: { Accept: 'application/json' },
    credentials: 'same-origin',
    signal,
  });
  if (!response.ok) {
    throw new ApiError(response.status, 'The application service could not complete the request.');
  }
  const body: unknown = await response.json();
  if (typeof body !== 'object' || body === null || !('status' in body) || !('database' in body)
    || body.status !== 'ok' || body.database !== 'connected') {
    throw new ApiError(response.status, 'The application service returned an unexpected response.');
  }
  return body as HealthStatus;
}
