import { describe, expect, it } from 'vitest';

// next.config.mjs is plain JavaScript and the project type-checks with
// allowJs: false, so it has no type declarations to import.
// @ts-expect-error -- untyped JavaScript config module
import nextConfig from '../../next.config.mjs';

type HeaderRule = { source: string; headers: { key: string; value: string }[] };

const FIREBASE_HOSTS = [
  'https://identitytoolkit.googleapis.com',
  'https://securetoken.googleapis.com',
  'https://firebaseinstallations.googleapis.com',
  'https://we-can-chat-13c4u.firebaseapp.com',
];

async function headerRules(): Promise<HeaderRule[]> {
  return (await nextConfig.headers()) as HeaderRule[];
}

async function cspFor(source: string): Promise<string> {
  const rule = (await headerRules()).find((entry) => entry.source === source);
  const policy = rule?.headers.find((header) => header.key === 'Content-Security-Policy');

  if (!policy) {
    throw new Error(`No Content-Security-Policy for source ${source}`);
  }

  return policy.value;
}

function directive(policy: string, name: string): string {
  const match = policy.split('; ').find((part) => part.startsWith(`${name} `));
  if (!match) throw new Error(`Missing ${name} directive`);
  return match;
}

describe('Content-Security-Policy headers', () => {
  it('keeps the default policy closed to third-party endpoints', async () => {
    const policy = await cspFor('/((?!login).*)');

    expect(directive(policy, 'connect-src')).toBe("connect-src 'self'");
    expect(directive(policy, 'frame-src')).toBe("frame-src 'none'");
    expect(directive(policy, 'frame-ancestors')).toBe("frame-ancestors 'none'");
    expect(directive(policy, 'object-src')).toBe("object-src 'none'");
    expect(directive(policy, 'base-uri')).toBe("base-uri 'self'");
    expect(directive(policy, 'form-action')).toBe("form-action 'self'");
    expect(policy).not.toMatch(
      /identitytoolkit|securetoken|firebaseinstallations|firebaseapp\.com|www\.google\.com|gstatic/,
    );
  });

  it('opens only the Firebase and reCAPTCHA endpoints on /login', async () => {
    const policy = await cspFor('/login');

    for (const host of FIREBASE_HOSTS) {
      expect(directive(policy, 'connect-src')).toContain(host);
    }

    expect(directive(policy, 'frame-src')).toContain('https://we-can-chat-13c4u.firebaseapp.com');
    expect(directive(policy, 'frame-src')).toContain('https://www.google.com/recaptcha/');
    expect(directive(policy, 'script-src')).toContain('https://www.google.com/recaptcha/');
    expect(directive(policy, 'script-src')).toContain('https://www.gstatic.com/recaptcha/');
  });

  it('does not loosen the remaining protections on /login', async () => {
    const policy = await cspFor('/login');

    expect(directive(policy, 'default-src')).toBe("default-src 'self'");
    expect(directive(policy, 'object-src')).toBe("object-src 'none'");
    expect(directive(policy, 'frame-ancestors')).toBe("frame-ancestors 'none'");
    expect(directive(policy, 'base-uri')).toBe("base-uri 'self'");
    expect(directive(policy, 'form-action')).toBe("form-action 'self'");
    expect(policy).not.toContain('*');
  });

  it('applies the same non-CSP security headers to both policies', async () => {
    const rules = await headerRules();
    const keys = (source: string) => {
      const rule = rules.find((entry) => entry.source === source);
      return rule?.headers.filter((header) => header.key !== 'Content-Security-Policy');
    };

    expect(keys('/login')).toEqual(keys('/((?!login).*)'));
    expect(keys('/login')).toEqual([
      { key: 'X-Frame-Options', value: 'DENY' },
      { key: 'X-Content-Type-Options', value: 'nosniff' },
      { key: 'Referrer-Policy', value: 'no-referrer' },
      { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()' },
    ]);
  });
});
