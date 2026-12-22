import { beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Tests for the Supabase sign-in bridge route, mirroring the design of the
 * original Firebase bridge (PR #19): fail-closed rate limiting first, then
 * server-side token verification, then the same signed sw_auth member cookie.
 */

const mocks = vi.hoisted(() => ({
  getUser: vi.fn(),
  consumeLoginAttempt: vi.fn(),
  clearLoginAttempts: vi.fn(),
  isMemberLoginConfigured: vi.fn(),
  isAuthSecretConfigured: vi.fn(),
  isFirebaseAdminEnvConfigured: vi.fn(),
  getMissingFirebaseAdminEnvVars: vi.fn(),
  describeLoginDependencyError: vi.fn(),
}));

vi.mock('../../lib/supabase-admin', () => ({
  getSupabaseAdminClient: () => ({ auth: { getUser: mocks.getUser } }),
}));
vi.mock('../../lib/passwords', () => ({
  isMemberLoginConfigured: mocks.isMemberLoginConfigured,
}));
vi.mock('../../lib/login-rate-limit', () => ({
  consumeLoginAttempt: mocks.consumeLoginAttempt,
  clearLoginAttempts: mocks.clearLoginAttempts,
}));
vi.mock('../../lib/login-env', () => ({
  isAuthSecretConfigured: mocks.isAuthSecretConfigured,
  isFirebaseAdminEnvConfigured: mocks.isFirebaseAdminEnvConfigured,
  getMissingFirebaseAdminEnvVars: mocks.getMissingFirebaseAdminEnvVars,
  describeLoginDependencyError: mocks.describeLoginDependencyError,
}));

import { POST } from '../../app/api/auth/supabase/route';

function makeRequest(body: unknown): Request {
  return new Request('http://localhost/api/auth/supabase', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

describe('POST /api/auth/supabase', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    process.env.SUPABASE_MEMBER_SIGNIN_ENABLED = 'true';
    mocks.consumeLoginAttempt.mockResolvedValue({ allowed: true, retryAfterSeconds: 900 });
    mocks.clearLoginAttempts.mockResolvedValue(undefined);
    mocks.getUser.mockReset();
    mocks.isMemberLoginConfigured.mockReturnValue(true);
    mocks.isAuthSecretConfigured.mockReturnValue(true);
    mocks.isFirebaseAdminEnvConfigured.mockReturnValue(true);
    mocks.getMissingFirebaseAdminEnvVars.mockReturnValue([]);
    mocks.describeLoginDependencyError.mockReturnValue('login_dependency_unknown');
  });

  it('rejects a missing token before any verification or rate-limit write', async () => {
    const response = await POST(makeRequest({}));
    expect(response.status).toBe(400);
    expect(mocks.getUser).not.toHaveBeenCalled();
    expect(mocks.consumeLoginAttempt).not.toHaveBeenCalled();
  });

  it('rejects a malformed body', async () => {
    const response = await POST(
      new Request('http://localhost/api/auth/supabase', { method: 'POST', body: 'not-json' }),
    );
    expect(response.status).toBe(400);
  });

  it('stays locked when member access is not configured', async () => {
    mocks.isMemberLoginConfigured.mockReturnValue(false);

    const response = await POST(makeRequest({ idToken: 'valid-token' }));
    expect(response.status).toBe(503);
    expect(mocks.consumeLoginAttempt).not.toHaveBeenCalled();
    expect(mocks.getUser).not.toHaveBeenCalled();
    expect(response.headers.get('set-cookie')).toBeNull();
  });

  it('returns 429 without verifying when the rate limit is exhausted', async () => {
    mocks.consumeLoginAttempt.mockResolvedValue({ allowed: false, retryAfterSeconds: 600 });
    const response = await POST(makeRequest({ idToken: 'token' }));
    expect(response.status).toBe(429);
    expect(response.headers.get('Retry-After')).toBe('600');
    expect(mocks.getUser).not.toHaveBeenCalled();
  });

  it('fails closed with 503 when the rate limiter is unavailable', async () => {
    mocks.consumeLoginAttempt.mockRejectedValue(new Error('firestore down'));
    const response = await POST(makeRequest({ idToken: 'token' }));
    expect(response.status).toBe(503);
    expect(mocks.getUser).not.toHaveBeenCalled();
  });

  it('returns 401 when Supabase rejects the token', async () => {
    mocks.getUser.mockResolvedValue({ data: { user: null }, error: { message: 'bad jwt' } });
    const response = await POST(makeRequest({ idToken: 'token' }));
    expect(response.status).toBe(401);
    expect(mocks.clearLoginAttempts).not.toHaveBeenCalled();
  });

  it('fails closed when provider sign-in is disabled', async () => {
    delete process.env.SUPABASE_MEMBER_SIGNIN_ENABLED;

    const response = await POST(makeRequest({ idToken: 'valid-token' }));
    expect(response.status).toBe(503);
    expect(mocks.consumeLoginAttempt).not.toHaveBeenCalled();
    expect(mocks.getUser).not.toHaveBeenCalled();
  });

  it('rejects a valid Supabase account that is not approved for membership', async () => {
    mocks.getUser.mockResolvedValue({
      data: { user: { id: 'user-123', app_metadata: {} } },
      error: null,
    });

    const response = await POST(makeRequest({ idToken: 'valid-token' }));
    expect(response.status).toBe(403);
    expect(mocks.clearLoginAttempts).not.toHaveBeenCalled();
  });

  it('rejects membership claims in untrusted user_metadata', async () => {
    mocks.getUser.mockResolvedValue({
      data: {
        user: {
          id: 'user-123',
          app_metadata: {},
          user_metadata: { memberApproved: true },
        },
      },
      error: null,
    });

    const response = await POST(makeRequest({ idToken: 'valid-token' }));
    expect(response.status).toBe(403);
  });

  it('issues the member sw_auth cookie on a valid token', async () => {
    mocks.getUser.mockResolvedValue({
      data: { user: { id: 'user-123', app_metadata: { memberApproved: true } } },
      error: null,
    });

    const response = await POST(makeRequest({ idToken: 'valid-token' }));
    expect(response.status).toBe(200);

    const setCookie = response.headers.get('set-cookie') ?? '';
    expect(setCookie).toContain('sw_auth=');
    expect(setCookie).toContain('HttpOnly');
    expect(setCookie).toMatch(/SameSite=lax/i);
    // Admin session must be cleared alongside member sign-in.
    expect(setCookie).toMatch(/sw_admin=;?.*Max-Age=0/);
    expect(mocks.clearLoginAttempts).toHaveBeenCalledWith(expect.anything(), 'member');
  });

  it('returns 503 when clearing the rate limit fails after a valid sign-in', async () => {
    mocks.getUser.mockResolvedValue({
      data: { user: { id: 'user-123', app_metadata: { memberApproved: true } } },
      error: null,
    });
    mocks.clearLoginAttempts.mockRejectedValue(new Error('firestore down'));
    const response = await POST(makeRequest({ idToken: 'valid-token' }));
    expect(response.status).toBe(503);
  });
});
