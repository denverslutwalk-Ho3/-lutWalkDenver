/**
 * Encrypted side-manifest for posts.storageOwnerHash (Phase 2).
 *
 * The NDJSON export redacts the ownership HMAC so it never sits in a plain
 * export file. When posts do carry real hashes, the export writes them to
 * `owner-hashes.json.enc` instead: AES-256-GCM with a key derived from
 * OWNER_HASH_PASSPHRASE via scrypt (node:crypto only, no new dependencies).
 * The import restores them with --owner-hash-manifest and the same passphrase.
 *
 * The passphrase is an owner secret: store it with the other migration
 * credentials, never in git, logs, or the export directory.
 */
import { createCipheriv, createDecipheriv, randomBytes, scryptSync } from 'node:crypto';

const KEY_LENGTH = 32;
const IV_LENGTH = 12;
const SALT_LENGTH = 16;

function deriveKey(passphrase, salt) {
  return scryptSync(passphrase, salt, KEY_LENGTH);
}

/** Serializes a post id -> ownership HMAC map into an encrypted payload. */
export function encryptOwnerHashes(hashes, passphrase) {
  const salt = randomBytes(SALT_LENGTH);
  const iv = randomBytes(IV_LENGTH);
  const cipher = createCipheriv('aes-256-gcm', deriveKey(passphrase, salt), iv);
  const ciphertext = Buffer.concat([
    cipher.update(JSON.stringify(hashes), 'utf8'),
    cipher.final(),
  ]);
  return JSON.stringify({
    version: 1,
    kdf: 'scrypt',
    salt: salt.toString('base64url'),
    iv: iv.toString('base64url'),
    tag: cipher.getAuthTag().toString('base64url'),
    ciphertext: ciphertext.toString('base64url'),
  });
}

/**
 * Decrypts a payload from encryptOwnerHashes back into the id -> hash map.
 * Throws on a wrong passphrase, tampering, or an unexpected format.
 */
export function decryptOwnerHashes(payload, passphrase) {
  const data = JSON.parse(payload);
  if (data.version !== 1 || data.kdf !== 'scrypt') {
    throw new Error('Unsupported owner-hash manifest format');
  }
  const decipher = createDecipheriv(
    'aes-256-gcm',
    deriveKey(passphrase, Buffer.from(data.salt, 'base64url')),
    Buffer.from(data.iv, 'base64url'),
  );
  decipher.setAuthTag(Buffer.from(data.tag, 'base64url'));
  const plaintext = Buffer.concat([
    decipher.update(Buffer.from(data.ciphertext, 'base64url')),
    decipher.final(),
  ]).toString('utf8');
  const hashes = JSON.parse(plaintext);
  if (typeof hashes !== 'object' || hashes === null || Array.isArray(hashes)) {
    throw new Error('Owner-hash manifest did not contain a post id -> hash map');
  }
  return hashes;
}
