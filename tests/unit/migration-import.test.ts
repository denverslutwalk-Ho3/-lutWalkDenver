import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { afterEach, describe, expect, it } from 'vitest';

import {
  REDACTED_STORAGE_OWNER_HASH,
  TABLE_MAPPINGS,
} from '../../scripts/migration/transforms.mjs';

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

function runDryRun(directory: string) {
  return spawnSync(process.execPath, [script, '--export-dir', directory, '--dry-run'], {
    encoding: 'utf8',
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

  it('fails closed when an ownership hash was redacted', () => {
    const directory = makeExportDirectory();
    writeFileSync(
      join(directory, 'posts.ndjson'),
      `${JSON.stringify({ id: 'post-1', storageOwnerHash: REDACTED_STORAGE_OWNER_HASH })}\n`,
    );

    const result = runDryRun(directory);

    expect(result.status).toBe(1);
    expect(result.stderr).toContain('secure manifest');
  });
});
