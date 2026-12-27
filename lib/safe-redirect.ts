/**
 * Returns `next` as a same-origin path, or `fallback` when it would leave the site.
 *
 * A prefix check alone is not enough: the URL parser treats `\` like `/` and
 * strips tabs and newlines, so `/\evil.com` and `/\t/evil.com` both resolve to
 * `http://evil.com/`. Resolving against the current origin and comparing the
 * result is what the browser will actually navigate to.
 */
export function safeInternalPath(next: string | null, origin: string, fallback: string): string {
  if (!next || !next.startsWith('/')) return fallback;

  let resolved: URL;
  try {
    resolved = new URL(next, origin);
  } catch {
    return fallback;
  }

  if (resolved.origin !== new URL(origin).origin) return fallback;
  return `${resolved.pathname}${resolved.search}${resolved.hash}`;
}
