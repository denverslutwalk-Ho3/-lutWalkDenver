import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { afterEach, describe, expect, it } from 'vitest';

import {
  REDACTED_STORAGE_OWNER_HASH,
  TABLE_MAPPINGS,
} from '../../scripts/migration/transforms.mjs';
import { encryptOwnerHashes } from '../../scripts/migration/owner-hashes.mjs';

const script = resolve(process.cwd(), 'scripts/migration/import-postgres.mjs');
const directories: string[] = [];

function makeExportDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'slutwalk-migration-'));
  directories.push(directory);
  for (const name of Object.keys(TABLE_MAPPINGS)) {
    writeFileSync(join(directory, `${name}.ndjson`), '');
  }
  return directory;
}

function runDryRun(directory: string, extraArgs: string[] = [], env: Record<string, string> = {}) {
  return spawnSync(process.execPath, [script, '--export-dir', directory, '--dry-run', ...extraArgs], {
    encoding: 'utf8',
    env: { ...process.env, ...env },
  });
}

afterEach(() => {
  for (const directory of directories.splice(0)) {
    rmSync(directory, { recursive: true, force: true });
  }
});

describe('migration import input validation', () => {
  it('accepts an empty export during dry-run', () => {
    const result = runDryRun(makeExportDirectory());

    expect(result.status).toBe(0);
    expect(JSON.parse(result.stdout).dryRun).toBe(true);
  });

  it('rejects a missing NDJSON file instead of treating it as empty', () => {
    const directory = makeExportDirectory();
    rmSync(join(directory, 'posts.ndjson'));

    const result = runDryRun(directory);

    expect(result.status).toBe(1);
    expect(result.stderr).toContain('Unable to read migration input');
    expect(result.stderr).toContain('posts.ndjson');
  });

  it('rejects malformed NDJSON', () => {
    const directory = makeExportDirectory();
    writeFileSync(join(directory, 'posts.ndjson'), 'not-json\n');

    const result = runDryRun(directory);

    expect(result.status).toBe(1);
    expect(result.stderr).toContain('Invalid NDJSON');
  });

  it('imports redacted ownership hashes as NULL and reports them', () => {
    const directory = makeExportDirectory();
    writeFileSync(
      join(directory, 'posts.ndjson'),
      `${JSON.stringify({ id: 'post-1', storageOwnerHash: REDACTED_STORAGE_OWNER_HASH })}\n`,
    );

    const result = runDryRun(directory);

    expect(result.status).toBe(0);
    const report = JSON.parse(result.stdout);
    expect(report.redactedOwnerHashes).toEqual([{ table: 'posts', id: 'post-1' }]);
    expect(result.stderr).toContain('storage_owner_hash=NULL');
  });

  it('restores redacted ownership hashes from an encrypted manifest', () => {
    const directory = makeExportDirectory();
    writeFileSync(
      join(directory, 'posts.ndjson'),
      `${JSON.stringify({ id: 'post-1', storageOwnerHash: REDACTED_STORAGE_OWNER_HASH })}\n`,
    );
    const passphrase = 'test-only-passphrase';
    const manifestPath = join(directory, 'owner-hashes.json.enc');
    writeFileSync(manifestPath, encryptOwnerHashes({ 'post-1': 'real-hmac-value' }, passphrase));

    const result = runDryRun(directory, ['--owner-hash-manifest', manifestPath], {
      OWNER_HASH_PASSPHRASE: passphrase,
    });

    expect(result.status).toBe(0);
    const report = JSON.parse(result.stdout);
    expect(report.redactedOwnerHashes).toEqual([]);
  });

  it('requires OWNER_HASH_PASSPHRASE when a manifest is given', () => {
    const directory = makeExportDirectory();
    const manifestPath = join(directory, 'owner-hashes.json.enc');
    writeFileSync(manifestPath, encryptOwnerHashes({ 'post-1': 'real-hmac-value' }, 'pw'));

    const result = runDryRun(directory, ['--owner-hash-manifest', manifestPath], {
      OWNER_HASH_PASSPHRASE: '',
    });

    expect(result.status).toBe(1);
    expect(result.stderr).toContain('OWNER_HASH_PASSPHRASE');
  });
});
