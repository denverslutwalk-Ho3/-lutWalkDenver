import { describe, expect, it } from 'vitest';
import nextConfig from '../../next.config.mjs';

/**
 * Guards the Content-Security-Policy that next.config.mjs applies to every
 * route. Sign-in is shared-password only (server-side), so the policy must
 * keep the browser talking exclusively to this origin and must not re-open
 * holes for third-party auth endpoints.
 */

type HeaderRule = { key: string; value: string };
type HeaderEntry = { source: string; headers: HeaderRule[] };

async function getCsp(): Promise<string> {
  const entries = (nextConfig.headers as unknown as () => Promise<HeaderEntry[]>)();
  const all = await entries;
  const global = all.find((entry) => entry.source === '/:path*');
  expect(global, 'global /:path* header rule').toBeDefined();
  const csp = global?.headers.find((header) => header.key === 'Content-Security-Policy');
  expect(csp, 'Content-Security-Policy header').toBeDefined();
  return csp!.value;
}

function directive(csp: string, name: string): string[] {
  const directive_ = csp
    .split(';')
    .map((part) => part.trim())
    .find((part) => part.startsWith(`${name} `));
  expect(directive_, `${name} directive present`).toBeDefined();
  return directive_!.split(/\s+/).slice(1);
}

describe('Content-Security-Policy', () => {
  it('restricts all fetch/script/frame traffic to this origin', async () => {
    delete process.env.NEXT_PUBLIC_SUPABASE_URL;
    const csp = await getCsp();

    // All data access (auth verification, database, storage) is server-side.
    expect(directive(csp, 'connect-src')).toEqual(["'self'"]);
    expect(directive(csp, 'script-src')).toEqual(["'self'", "'unsafe-inline'"]);
    expect(directive(csp, 'frame-src')).toEqual(["'none'"]);
  });

  it('allows only the configured Supabase project origin when the bridge is enabled', async () => {
    process.env.NEXT_PUBLIC_SUPABASE_URL = 'https://example-project.supabase.co';
    try {
      const csp = await getCsp();
      expect(directive(csp, 'connect-src')).toEqual(["'self'", 'https://example-project.supabase.co']);
      // No script/frame/Google allowances may appear with the bridge.
      expect(directive(csp, 'script-src')).toEqual(["'self'", "'unsafe-inline'"]);
      expect(directive(csp, 'frame-src')).toEqual(["'none'"]);
      expect(directive(csp, 'connect-src')).not.toContain('https://apis.google.com');
      expect(directive(csp, 'connect-src')).not.toContain('https://*.googleapis.com');
    } finally {
      delete process.env.NEXT_PUBLIC_SUPABASE_URL;
    }
  });

  it('does not allow Google/Firebase auth endpoints', async () => {
    // Removed with the provider sign-in bridge; these origins must not creep
    // back in without a client-side auth flow returning to the codebase.
    const csp = await getCsp();
    for (const origin of [
      'https://apis.google.com',
      'https://*.googleapis.com',
      'https://www.gstatic.com',
      'https://www.google.com',
      'https://*.firebaseio.com',
      'wss://*.firebaseio.com',
    ]) {
      for (const name of ['connect-src', 'script-src', 'img-src', 'frame-src']) {
        expect(directive(csp, name), `${origin} absent from ${name}`).not.toContain(origin);
      }
    }
  });

  it('keeps the hardening directives intact', async () => {
    const csp = await getCsp();
    expect(directive(csp, 'frame-ancestors')).toEqual(["'none'"]);
    expect(directive(csp, 'object-src')).toEqual(["'none'"]);
    expect(directive(csp, 'base-uri')).toEqual(["'self'"]);
    expect(directive(csp, 'form-action')).toEqual(["'self'"]);
    expect(directive(csp, 'default-src')).toEqual(["'self'"]);
  });
});
