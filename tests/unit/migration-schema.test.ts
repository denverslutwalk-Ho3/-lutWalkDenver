import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { describe, expect, it } from 'vitest';

import { TABLE_MAPPINGS } from '../../scripts/migration/transforms.mjs';

/**
 * Guards the Phase 2 target schema: scripts/migration/schema.sql is the
 * authoritative DDL and must match TABLE_MAPPINGS column-for-column, so the
 * import can never target columns the schema does not define (or vice versa).
 */

const schemaPath = resolve(process.cwd(), 'scripts/migration/schema.sql');
const TABLE_CONSTRAINT_START = new Set(['primary', 'constraint', 'unique', 'foreign', 'check']);

function parseSchemaTables(sql: string): Record<string, string[]> {
  const tables: Record<string, string[]> = {};
  for (const match of sql.matchAll(/create table (\w+)\s*\(([\s\S]*?)\);/gi)) {
    const [, name, body] = match;
    tables[name] = body
      .split('\n')
      .map((line) => line.trim().replace(/,$/, ''))
      .filter((line) => line.length > 0 && !line.startsWith('--'))
      .map((line) => line.split(/\s+/)[0])
      .filter((token) => !TABLE_CONSTRAINT_START.has(token.toLowerCase()));
  }
  return tables;
}

const tables = parseSchemaTables(readFileSync(schemaPath, 'utf8'));

describe('migration schema.sql', () => {
  it('defines a table for every TABLE_MAPPINGS entry', () => {
    expect(Object.keys(tables).length).toBeGreaterThan(0);
    for (const mapping of Object.values(TABLE_MAPPINGS)) {
      expect(tables[mapping.table], `schema table ${mapping.table}`).toBeDefined();
    }
  });

  it('matches the mapped columns exactly, including the id primary key', () => {
    for (const mapping of Object.values(TABLE_MAPPINGS)) {
      const expected = ['id', ...Object.values(mapping.columns)].sort();
      const actual = [...(tables[mapping.table] ?? [])].sort();
      expect(actual, `columns of ${mapping.table}`).toEqual(expected);
    }
  });

  it('defines the forward-looking login_rate_limits table outside the import mappings', () => {
    expect(tables.login_rate_limits).toEqual(
      expect.arrayContaining(['address_key', 'role', 'attempts', 'window_started_at', 'expires_at']),
    );
    expect(TABLE_MAPPINGS.internal_login_rate_limits).toBeUndefined();
  });
});
