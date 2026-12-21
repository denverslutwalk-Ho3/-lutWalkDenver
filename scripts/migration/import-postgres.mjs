#!/usr/bin/env node
/**
 * Phase 2 import: NDJSON export -> Postgres (Supabase EU target).
 * Idempotent: every table inserts with ON CONFLICT (id) DO UPDATE, so a
 * re-run after a delta sync converges instead of duplicating.
 *
 * `--dry-run` validates every row against the schema mappings and prints the
 * would-be row counts without touching any database.
 *
 * Env: SUPABASE_DB_URL (postgres connection string; server-side only, never
 * NEXT_PUBLIC_, never committed).
 *
 * Usage:
 *   node scripts/migration/import-postgres.mjs --export-dir <dir> [--dry-run]
 */
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { TABLE_MAPPINGS, documentToRow, toDatabaseParams } from './transforms.mjs';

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

async function importTable(client, mapping, docs, dryRun) {
  const rows = docs.map((doc) => documentToRow(mapping, doc));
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

async function main() {
  const dirIndex = process.argv.indexOf('--export-dir');
  const dir = dirIndex > -1 ? process.argv[dirIndex + 1] : null;
  const dryRun = process.argv.includes('--dry-run');
  if (!dir) {
    console.error('Usage: node scripts/migration/import-postgres.mjs --export-dir <dir> [--dry-run]');
    process.exit(1);
  }

  // Subcollections first-class: replies/audit NDJSON files carry their parent id.
  const tables = Object.entries(TABLE_MAPPINGS);
  const totals = {};

  if (dryRun) {
    for (const [name, mapping] of tables) {
      const docs = await readNdjson(dir, name);
      totals[mapping.table] = await importTable(null, mapping, docs, true);
      console.error(`dry-run ${mapping.table}: ${totals[mapping.table]} rows`);
    }
    console.log(JSON.stringify({ dryRun: true, totals }, null, 2));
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
      const docs = await readNdjson(dir, name);
      totals[mapping.table] = await importTable(client, mapping, docs, false);
      console.error(`imported ${mapping.table}: ${totals[mapping.table]} rows`);
    }
    await client.query('commit');
  } catch (err) {
    await client.query('rollback');
    throw err;
  } finally {
    await client.end();
  }
  console.log(JSON.stringify({ dryRun: false, totals }, null, 2));
}

main().catch((err) => {
  console.error('import failed:', err);
  process.exit(1);
});
