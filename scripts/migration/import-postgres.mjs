#!/usr/bin/env node
/**
 * Phase 2 import: NDJSON export -> Postgres (Supabase EU target).
 * Idempotent: every table inserts with ON CONFLICT (id) DO UPDATE, so a
 * re-run after a delta sync converges instead of duplicating.
 *
 * Rows whose posts.storageOwnerHash was redacted by the export are imported
 * with storage_owner_hash = NULL and listed in the `redactedOwnerHashes`
 * report field; they never abort the import. Pass --owner-hash-manifest with
 * the export's encrypted owner-hashes.json.enc (and OWNER_HASH_PASSPHRASE) to
 * restore the real HMACs instead. The real HMAC never appears in the NDJSON.
 *
 * `--dry-run` validates every row against the schema mappings and prints the
 * would-be row counts without touching any database.
 *
 * Env: SUPABASE_DB_URL (postgres connection string; server-side only, never
 * NEXT_PUBLIC_, never committed). OWNER_HASH_PASSPHRASE decrypts the optional
 * owner-hash manifest; keep it with the other migration secrets.
 *
 * Usage:
 *   node scripts/migration/import-postgres.mjs --export-dir <dir> [--dry-run] [--owner-hash-manifest <path>]
 */
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { decryptOwnerHashes } from './owner-hashes.mjs';
import {
  TABLE_MAPPINGS,
  documentToRow,
  isRedactedStorageOwnerHash,
  toDatabaseParams,
} from './transforms.mjs';

async function readNdjson(dir, name) {
  const path = join(dir, `${name}.ndjson`);
  let raw;
  try {
    raw = readFileSync(path, 'utf8');
  } catch (err) {
    throw new Error(`Unable to read migration input ${path}: ${err.message}`);
  }
  try {
    const lines = raw.split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
    return lines.map((line) => JSON.parse(line));
  } catch (err) {
    throw new Error(`Invalid NDJSON in ${path}: ${err.message}`);
  }
}

async function importTable(client, mapping, docs, dryRun, redacted) {
  const rows = docs.map((doc) => documentToRow(mapping, doc));
  for (const doc of docs) {
    if (isRedactedStorageOwnerHash(doc)) {
      redacted.push({ table: mapping.table, id: doc.id });
    }
  }
  const jsonColumns = Object.entries(mapping.columns)
    .filter(([docField]) => mapping.jsonColumns?.includes(docField))
    .map(([, col]) => col);
  if (dryRun) return rows.length;
  for (const row of rows) {
    const cols = Object.keys(row);
    const params = toDatabaseParams(row, jsonColumns);
    const placeholders = cols.map((_, i) => `$${i + 1}`).join(', ');
    // Re-bind the same parameter positions in DO UPDATE SET (Postgres does not
    // accept parameters as excluded.<positional>); keeps the import idempotent.
    const updates = cols.filter((c) => c !== 'id').map((c) => `${c} = $${cols.indexOf(c) + 1}`);
    await client.query(
      `insert into ${mapping.table} (${cols.join(', ')}) values (${placeholders})
       on conflict (id) do update set ${updates.join(', ')}`,
      params,
    );
  }
  return rows.length;
}

function restoreOwnerHashes(docs, ownerHashes) {
  if (!ownerHashes) return docs;
  return docs.map((doc) => {
    if (isRedactedStorageOwnerHash(doc) && typeof ownerHashes[doc.id] === 'string') {
      return { ...doc, storageOwnerHash: ownerHashes[doc.id] };
    }
    return doc;
  });
}

function reportRedacted(redacted) {
  if (redacted.length === 0) return;
  console.error(
    `warning: ${redacted.length} row(s) imported with storage_owner_hash=NULL ` +
      '(redacted ownership HMAC; restore separately if needed): ' +
      redacted.map((entry) => `${entry.table}/${entry.id}`).join(', '),
  );
}

async function main() {
  const dirIndex = process.argv.indexOf('--export-dir');
  const dir = dirIndex > -1 ? process.argv[dirIndex + 1] : null;
  const dryRun = process.argv.includes('--dry-run');
  const manifestIndex = process.argv.indexOf('--owner-hash-manifest');
  const ownerManifestPath = manifestIndex > -1 ? process.argv[manifestIndex + 1] : null;
  if (!dir) {
    console.error('Usage: node scripts/migration/import-postgres.mjs --export-dir <dir> [--dry-run] [--owner-hash-manifest <path>]');
    process.exit(1);
  }

  let ownerHashes = null;
  if (ownerManifestPath) {
    const passphrase = process.env.OWNER_HASH_PASSPHRASE;
    if (!passphrase) {
      console.error('Missing OWNER_HASH_PASSPHRASE for --owner-hash-manifest.');
      process.exit(1);
    }
    ownerHashes = decryptOwnerHashes(readFileSync(ownerManifestPath, 'utf8'), passphrase);
    console.error(`owner hashes: loaded ${Object.keys(ownerHashes).length} entries from ${ownerManifestPath}`);
  }

  // Subcollections first-class: replies/audit NDJSON files carry their parent id.
  const tables = Object.entries(TABLE_MAPPINGS);
  const totals = {};
  const redacted = [];

  if (dryRun) {
    for (const [name, mapping] of tables) {
      const docs = restoreOwnerHashes(await readNdjson(dir, name), ownerHashes);
      totals[mapping.table] = await importTable(null, mapping, docs, true, redacted);
      console.error(`dry-run ${mapping.table}: ${totals[mapping.table]} rows`);
    }
    reportRedacted(redacted);
    console.log(JSON.stringify({ dryRun: true, totals, redactedOwnerHashes: redacted }, null, 2));
    return;
  }

  const { SUPABASE_DB_URL } = process.env;
  if (!SUPABASE_DB_URL) {
    console.error('Missing SUPABASE_DB_URL.');
    process.exit(1);
  }
  const { Client } = await import('pg');
  const client = new Client({ connectionString: SUPABASE_DB_URL });
  await client.connect();
  try {
    await client.query('begin');
    // Parents before children so foreign keys resolve.
    const order = [
      'posts', 'post_replies', 'messages', 'events', 'products',
      'galleryAssets', 'aiAgents', 'reports', 'report_audit',
      'communityAgreementAcceptances',
    ];
    for (const name of order) {
      const mapping = TABLE_MAPPINGS[name];
      const docs = restoreOwnerHashes(await readNdjson(dir, name), ownerHashes);
      totals[mapping.table] = await importTable(client, mapping, docs, false, redacted);
      console.error(`imported ${mapping.table}: ${totals[mapping.table]} rows`);
    }
    await client.query('commit');
  } catch (err) {
    await client.query('rollback');
    throw err;
  } finally {
    await client.end();
  }
  reportRedacted(redacted);
  console.log(JSON.stringify({ dryRun: false, totals, redactedOwnerHashes: redacted }, null, 2));
}

main().catch((err) => {
  console.error('import failed:', err);
  process.exit(1);
});
