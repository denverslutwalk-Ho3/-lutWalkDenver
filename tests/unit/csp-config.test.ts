import { describe, expect, it } from 'vitest';
import nextConfig from '../../next.config.mjs';

/**
 * Guards the Content-Security-Policy that next.config.mjs applies to every
 * route. The CSP must keep allowing the client-side Firebase Auth endpoints
 * used by app/components/FirebaseSignIn.tsx (email/password, Google popup,
 * phone via reCAPTCHA) without re-opening holes the policy exists to close.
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
  it('allows the Firebase Auth endpoints required by FirebaseSignIn', async () => {
    const csp = await getCsp();

    const connect = directive(csp, 'connect-src');
    expect(connect).toContain("'self'");
    expect(connect).toContain('https://apis.google.com');
    expect(connect).toContain('https://*.googleapis.com');

    // Phone sign-in loads the reCAPTCHA script and renders its widget in a
    // Google-hosted iframe.
    expect(directive(csp, 'script-src')).toContain('https://www.gstatic.com');
    expect(directive(csp, 'script-src')).toContain('https://www.google.com');
    expect(directive(csp, 'script-src')).toContain('https://apis.google.com');
    expect(directive(csp, 'img-src')).toContain('https://www.google.com');
    expect(directive(csp, 'frame-src')).toContain('https://www.google.com');
  });

  it('does not allow client-side Firestore/Realtime Database connections', async () => {
    // Firestore and Storage are server-side only; the browser never talks to
    // firebaseio.com directly.
    const csp = await getCsp();
    expect(directive(csp, 'connect-src')).not.toContain('https://*.firebaseio.com');
    expect(directive(csp, 'connect-src')).not.toContain('wss://*.firebaseio.com');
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
