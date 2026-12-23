import { beforeEach, describe, expect, it, vi } from 'vitest';

const reply = (status, body) => Promise.resolve(new Response(body && JSON.stringify(body), { status }));
const session = (token) => reply(200, { accessToken: token, user: { fullName: 'Asha' } });
const expired = () => reply(401, { code: 'UNAUTHENTICATED', detail: 'Sign in to continue.' });

describe('api', () => {
  let client;
  beforeEach(async () => {
    vi.resetModules();
    client = await import('./api.js');
  });

  it('renews an expired token once for all waiting calls, then repeats them', async () => {
    let token = null;
    const refreshes = [];
    vi.stubGlobal('fetch', vi.fn((url, options) => {
      if (url.endsWith('/auth/refresh')) {
        refreshes.push(url);
        token = 'fresh';
        return session('fresh');
      }
      return token && options.headers.Authorization === 'Bearer fresh' ? reply(200, { ok: true }) : expired();
    }));

    const results = await Promise.all([client.api('/wallets/me'), client.api('/users/me')]);

    expect(results).toEqual([{ ok: true }, { ok: true }]);
    expect(refreshes).toHaveLength(1);
  });

  it('tries again when another tab has just refreshed', async () => {
    vi.stubGlobal('fetch', vi.fn()
      .mockReturnValueOnce(reply(401, { code: 'REFRESH_TOKEN_ROTATED' }))
      .mockReturnValueOnce(session('fresh')));
    await expect(client.refresh()).resolves.toEqual({ fullName: 'Asha' });
  });

  it('exposes the error code and field messages', async () => {
    vi.stubGlobal('fetch', () => reply(400, {
      code: 'VALIDATION_FAILED', detail: 'Some fields are invalid.', errors: { amount: 'Enter an amount.' },
    }));
    await expect(client.api('/transfers')).rejects.toMatchObject({
      status: 400, code: 'VALIDATION_FAILED', fields: { amount: 'Enter an amount.' },
    });
  });

  it('explains a lost connection', async () => {
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('failed')));
    await expect(client.api('/wallets/me')).rejects.toMatchObject({ status: 0, code: 'NETWORK' });
  });

  it('leaves empty filters out of the query string', () => {
    expect(client.query({ direction: '', from: '2026-12-01', page: 0 })).toBe('?from=2026-12-01&page=0');
    expect(client.query({ direction: '' })).toBe('');
  });
});
