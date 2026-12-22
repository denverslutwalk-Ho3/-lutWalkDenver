import { describe, expect, it } from 'vitest';

import {
  decryptOwnerHashes,
  encryptOwnerHashes,
} from '../../scripts/migration/owner-hashes.mjs';

/**
 * Guards the encrypted storageOwnerHash side-manifest: the ownership HMAC must
 * survive the Firestore -> Postgres migration without ever appearing in the
 * plain NDJSON export, and decryption must fail closed on a wrong passphrase
 * or tampering.
 */

describe('owner-hash manifest encryption', () => {
  it('round-trips an id -> hash map without leaking hashes into the payload', () => {
    const hashes = { 'post-1': 'hmac-a', 'post-2': 'hmac-b' };
    const payload = encryptOwnerHashes(hashes, 'correct horse');

    expect(payload).not.toContain('hmac-a');
    expect(payload).not.toContain('hmac-b');
    expect(decryptOwnerHashes(payload, 'correct horse')).toEqual(hashes);
  });

  it('produces different payloads for the same input (random salt and iv)', () => {
    const a = encryptOwnerHashes({ 'post-1': 'hmac-a' }, 'pw');
    const b = encryptOwnerHashes({ 'post-1': 'hmac-a' }, 'pw');
    expect(a).not.toBe(b);
  });

  it('rejects a wrong passphrase', () => {
    const payload = encryptOwnerHashes({ 'post-1': 'hmac-a' }, 'right');
    expect(() => decryptOwnerHashes(payload, 'wrong')).toThrow();
  });

  it('rejects tampered ciphertext', () => {
    const payload = JSON.parse(encryptOwnerHashes({ 'post-1': 'hmac-a' }, 'pw'));
    payload.ciphertext = Buffer.from('AAAA').toString('base64url');
    expect(() => decryptOwnerHashes(JSON.stringify(payload), 'pw')).toThrow();
  });

  it('rejects an unsupported manifest format', () => {
    expect(() => decryptOwnerHashes(JSON.stringify({ version: 99 }), 'pw')).toThrow(
      'Unsupported owner-hash manifest format',
    );
  });
});
