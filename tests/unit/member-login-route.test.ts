import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  consumeLoginAttempt: vi.fn(),
  clearLoginAttempts: vi.fn(),
  isMemberLoginConfigured: vi.fn(),
  verifyMemberPassword: vi.fn(),
  signToken: vi.fn(),
  memberPasswordVersion: vi.fn(),
  isAuthSecretConfigured: vi.fn(),
  isFirebaseAdminEnvConfigured: vi.fn(),
  getMissingFirebaseAdminEnvVars: vi.fn(),
  describeLoginDependencyError: vi.fn(),
}));

vi.mock('../../lib/login-rate-limit', () => ({
  consumeLoginAttempt: mocks.consumeLoginAttempt,
  clearLoginAttempts: mocks.clearLoginAttempts,
}));

vi.mock('../../lib/passwords', () => ({
  isMemberLoginConfigured: mocks.isMemberLoginConfigured,
  verifyMemberPassword: mocks.verifyMemberPassword,
}));

vi.mock('../../lib/auth', () => ({
  signToken: mocks.signToken,
}));

vi.mock('../../lib/session-version', () => ({
  memberPasswordVersion: mocks.memberPasswordVersion,
}));

vi.mock('../../lib/login-env', () => ({
  isAuthSecretConfigured: mocks.isAuthSecretConfigured,
  isFirebaseAdminEnvConfigured: mocks.isFirebaseAdminEnvConfigured,
  getMissingFirebaseAdminEnvVars: mocks.getMissingFirebaseAdminEnvVars,
  describeLoginDependencyError: mocks.describeLoginDependencyError,
}));

import { POST } from '../../app/api/auth/login/route';

describe('POST /api/auth/login', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.isMemberLoginConfigured.mockReturnValue(true);
    mocks.consumeLoginAttempt.mockResolvedValue({ allowed: true });
    mocks.clearLoginAttempts.mockResolvedValue(undefined);
    mocks.memberPasswordVersion.mockReturnValue('test-version');
    mocks.isAuthSecretConfigured.mockReturnValue(true);
    mocks.isFirebaseAdminEnvConfigured.mockReturnValue(true);
    mocks.getMissingFirebaseAdminEnvVars.mockReturnValue([]);
    mocks.describeLoginDependencyError.mockReturnValue('login_dependency_unknown');
  });

  it('rejects an incorrect member password', async () => {
    mocks.verifyMemberPassword.mockReturnValue(false);

    const response = await POST(new Request('http://localhost/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ password: 'wrong' }),
      headers: { 'Content-Type': 'application/json' },
    }));

    expect(response.status).toBe(401);
    expect(mocks.signToken).not.toHaveBeenCalled();
  });

  it('issues only the member role cookie for a valid password', async () => {
    mocks.verifyMemberPassword.mockReturnValue(true);
    mocks.signToken.mockReturnValue('signed-member-token');

    const response = await POST(new Request('http://localhost/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ password: 'authorized-test-password' }),
      headers: { 'Content-Type': 'application/json' },
    }));

    expect(response.status).toBe(200);
    expect(mocks.signToken).toHaveBeenCalledWith({
      sub: 'member',
      pv: 'test-version',
    });
    const setCookie = response.headers.get('set-cookie') ?? '';
    expect(setCookie).toContain('sw_auth=signed-member-token');
    expect(setCookie).not.toContain('sw_admin=signed-member-token');
    expect(setCookie).toMatch(/sw_admin=;.*Max-Age=0/i);
  });

  it('marks the member session cookie HttpOnly, SameSite=Lax, site-wide and Secure in production', async () => {
    const originalNodeEnv = process.env.NODE_ENV;
    process.env = { ...process.env, NODE_ENV: 'production' };
    mocks.verifyMemberPassword.mockReturnValue(true);
    mocks.signToken.mockReturnValue('signed-member-token');

    try {
      const response = await POST(new Request('http://localhost/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ password: 'authorized-test-password' }),
        headers: { 'Content-Type': 'application/json' },
      }));
      const setCookie = response.headers.get('set-cookie') ?? '';

      expect(setCookie).toMatch(/sw_auth=signed-member-token/);
      expect(setCookie).toMatch(/HttpOnly/i);
      expect(setCookie).toMatch(/SameSite=lax/i);
      expect(setCookie).toMatch(/Path=\//i);
      expect(setCookie).toMatch(/Secure/i);
      expect(setCookie).toMatch(/Max-Age=2592000/i);
    } finally {
      process.env = { ...process.env, NODE_ENV: originalNodeEnv };
    }
  });

  it('returns 429 with Retry-After once the rate limit is exceeded', async () => {
    mocks.consumeLoginAttempt.mockResolvedValue({ allowed: false, retryAfterSeconds: 900 });

    const response = await POST(new Request('http://localhost/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ password: 'authorized-test-password' }),
      headers: { 'Content-Type': 'application/json' },
    }));

    expect(response.status).toBe(429);
    expect(response.headers.get('retry-after')).toBe('900');
    expect(mocks.verifyMemberPassword).not.toHaveBeenCalled();
    expect(mocks.signToken).not.toHaveBeenCalled();
  });

  it('stays locked when AUTH_SECRET is not configured', async () => {
    mocks.isAuthSecretConfigured.mockReturnValue(false);

    const response = await POST(new Request('http://localhost/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ password: 'authorized-test-password' }),
      headers: { 'Content-Type': 'application/json' },
    }));

    expect(response.status).toBe(503);
    expect(mocks.consumeLoginAttempt).not.toHaveBeenCalled();
  });
});
