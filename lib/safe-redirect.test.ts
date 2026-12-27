import { describe, expect, it } from 'vitest';

import { safeInternalPath } from './safe-redirect';

const ORIGIN = 'https://slutwalkdenver.gay';
const FALLBACK = '/community';

describe('safeInternalPath', () => {
  it('keeps internal paths with query and hash', () => {
    expect(safeInternalPath('/care', ORIGIN, FALLBACK)).toBe('/care');
    expect(safeInternalPath('/bulletin/1?x=2#top', ORIGIN, FALLBACK)).toBe('/bulletin/1?x=2#top');
  });

  it('falls back when next is missing or not a path', () => {
    expect(safeInternalPath(null, ORIGIN, FALLBACK)).toBe(FALLBACK);
    expect(safeInternalPath('', ORIGIN, FALLBACK)).toBe(FALLBACK);
    expect(safeInternalPath('https://evil.com', ORIGIN, FALLBACK)).toBe(FALLBACK);
    expect(safeInternalPath('javascript:alert(1)', ORIGIN, FALLBACK)).toBe(FALLBACK);
  });

  it('rejects protocol-relative and backslash/whitespace tricks that leave the origin', () => {
    expect(safeInternalPath('//evil.com', ORIGIN, FALLBACK)).toBe(FALLBACK);
    expect(safeInternalPath('/\\evil.com', ORIGIN, FALLBACK)).toBe(FALLBACK);
    expect(safeInternalPath('/\t/evil.com', ORIGIN, FALLBACK)).toBe(FALLBACK);
    expect(safeInternalPath('/\n/evil.com', ORIGIN, FALLBACK)).toBe(FALLBACK);
  });
});
