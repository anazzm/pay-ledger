// The access token lives only in memory, where injected scripts cannot read it back from storage.
// The refresh token is an HttpOnly cookie that this code never sees.
let accessToken = null;
let refreshInFlight = null;

export class ApiError extends Error {
  constructor(status, problem) {
    super(problem?.detail ?? 'The server could not be reached. Check your connection and try again.');
    this.status = status;
    this.code = problem?.code ?? 'NETWORK';
    this.fields = problem?.errors ?? {};
  }
}

async function send(path, { method = 'GET', body, headers = {} } = {}) {
  let response;
  try {
    response = await fetch(`/api/v1${path}`, {
      method,
      headers: {
        ...(body ? { 'Content-Type': 'application/json' } : {}),
        ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
        ...headers,
      },
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0);
  }
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    throw new ApiError(response.status, data);
  }
  return data;
}

async function startSession(path, body) {
  const session = await send(`/auth/${path}`, { method: 'POST', body });
  accessToken = session.accessToken;
  return session.user;
}

export const login = (credentials) => startSession('login', credentials);
export const register = (details) => startSession('register', details);

/** Several calls may find the token expired at once. They all share one refresh. */
export function refresh() {
  refreshInFlight ??= startSession('refresh')
    .catch((error) => {
      // Another tab refreshed first, so the browser already holds the newer cookie.
      if (error.code === 'REFRESH_TOKEN_ROTATED') return startSession('refresh');
      throw error;
    })
    .finally(() => {
      refreshInFlight = null;
    });
  return refreshInFlight;
}

export async function logout() {
  try {
    await send('/auth/logout', { method: 'POST' });
  } finally {
    accessToken = null;
  }
}

/** Calls the API and, if the access token has expired, renews it and tries once more. */
export async function api(path, options) {
  try {
    return await send(path, options);
  } catch (error) {
    if (error.status !== 401) throw error;
    await refresh();
    return send(path, options);
  }
}

export function query(params) {
  const entries = Object.entries(params).filter(([, value]) => value !== '' && value != null);
  return entries.length ? `?${new URLSearchParams(entries)}` : '';
}
