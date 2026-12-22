import { describe, expect, it } from 'vitest';
import { evaluateLoginAttempt, resolveRateLimitAddress } from './login-rate-limit';

describe('login rate limit window', () => {
  it('allows ten attempts and rejects further attempts until the window expires', () => {
    const startedAt = 1_000_000;
    let state: { attempts: number; windowStartedAt: number } | null = null;

    for (let attempt = 0; attempt < 10; attempt += 1) {
      const result = evaluateLoginAttempt(state, startedAt + attempt);
      expect(result.allowed).toBe(true);
      if (result.allowed) state = result.state;
    }

    const blocked = evaluateLoginAttempt(state, startedAt + 10);
    expect(blocked).toMatchObject({ allowed: false, retryAfterSeconds: 900 });

    const afterWindow = evaluateLoginAttempt(state, startedAt + 15 * 60 * 1000);
    expect(afterWindow).toMatchObject({
      allowed: true,
      state: { attempts: 1, windowStartedAt: startedAt + 15 * 60 * 1000 },
    });
  });
});

describe('resolveRateLimitAddress', () => {
  it('uses the last X-Forwarded-For entry appended by the trusted proxy', () => {
    const request = new Request('http://localhost/api/auth/login', {
      headers: { 'x-forwarded-for': '1.2.3.4, 5.6.7.8' },
    });
    expect(resolveRateLimitAddress(request)).toBe('5.6.7.8');
  });

  it('falls back to X-Real-IP when X-Forwarded-For is absent', () => {
    const request = new Request('http://localhost/api/auth/login', {
      headers: { 'x-real-ip': '9.9.9.9' },
    });
    expect(resolveRateLimitAddress(request)).toBe('9.9.9.9');
  });

  it('fails closed instead of sharing a bucket when no address is available', () => {
    const request = new Request('http://localhost/api/auth/login');
    expect(() => resolveRateLimitAddress(request)).toThrow(
      'Unable to determine client address for login rate limiting',
    );
  });
});
