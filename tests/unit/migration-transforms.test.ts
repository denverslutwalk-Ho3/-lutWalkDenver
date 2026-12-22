import { describe, expect, it } from 'vitest';
import {
  TABLE_MAPPINGS,
  POST_INTERNAL_FIELDS,
  REDACTED_STORAGE_OWNER_HASH,
  documentToExport,
  documentToRow,
  flattenTimestamps,
  isRedactedStorageOwnerHash,
  toDatabaseParams,
} from '../../scripts/migration/transforms.mjs';

/**
 * Guards the Phase 2 migration transforms. These rules are what guarantee the
 * migration preserves community content exactly: timestamps survive as ISO
 * strings, IDs are kept, internal anti-hijack fields never leak into export
 * files, and unknown document fields cannot reach the target database.
 */

const firestoreTimestamp = {
  // Firestore admin Timestamp instances expose toDate(); JSON form has _seconds.
  toDate: () => new Date('2026-12-01T10:00:00.000Z'),
};

describe('flattenTimestamps', () => {
  it('converts Firestore Timestamp objects to ISO strings', () => {
    expect(flattenTimestamps(firestoreTimestamp)).toBe('2026-12-01T10:00:00.000Z');
  });

  it('converts nested timestamps inside maps and arrays', () => {
    const input = {
      createdAt: firestoreTimestamp,
      rsvps: [{ status: 'attending', updatedAt: firestoreTimestamp }],
      meta: { at: firestoreTimestamp },
      plain: 'text',
      count: 3,
    };
    const out = flattenTimestamps(input) as Record<string, any>;
    expect(out.createdAt).toBe('2026-12-01T10:00:00.000Z');
    expect(out.rsvps[0].updatedAt).toBe('2026-12-01T10:00:00.000Z');
    expect(out.meta.at).toBe('2026-12-01T10:00:00.000Z');
    expect(out.plain).toBe('text');
  });

  it('leaves primitives, null, and undefined untouched', () => {
    expect(flattenTimestamps(null)).toBeNull();
    expect(flattenTimestamps(undefined)).toBeUndefined();
    expect(flattenTimestamps('x')).toBe('x');
    expect(flattenTimestamps(0)).toBe(0);
  });
});

describe('documentToExport', () => {
  it('keeps the document id and flattens timestamps', () => {
    const exported = documentToExport(TABLE_MAPPINGS.posts, 'abc123', {
      title: 'Hello',
      createdAt: firestoreTimestamp,
    });
    expect(exported.id).toBe('abc123');
    expect(exported.createdAt).toBe('2026-12-01T10:00:00.000Z');
  });

  it('redacts storageOwnerHash instead of exporting the HMAC', () => {
    // The storage-ownership hash is an anti-hijack control; it must never sit
    // unencrypted in an export file. Import stores NULL for the redacted
    // marker and reports the document id instead of aborting the migration.
    const exported = documentToExport(TABLE_MAPPINGS.posts, 'abc123', {
      title: 'Hello',
      storageOwnerHash: 'hmac-value',
    });
    expect(exported.storageOwnerHash).toBe(REDACTED_STORAGE_OWNER_HASH);
    expect(POST_INTERNAL_FIELDS).toContain('storageOwnerHash');
    expect(isRedactedStorageOwnerHash(exported)).toBe(true);
    const row = documentToRow(TABLE_MAPPINGS.posts, exported);
    expect(row.storage_owner_hash).toBeNull();
  });

  it('leaves documents without a storage hash untouched', () => {
    const exported = documentToExport(TABLE_MAPPINGS.messages, 'm1', {
      sender: 'Member',
      text: 'hi',
      encrypted: true,
    });
    expect(exported).toEqual({ id: 'm1', sender: 'Member', text: 'hi', encrypted: true });
  });
});

describe('documentToRow', () => {
  it('maps every real post field to its schema column', () => {
    const row = documentToRow(TABLE_MAPPINGS.posts, {
      id: 'p1',
      title: 't',
      text: 'b',
      category: 'general',
      imageUrl: null,
      storagePath: 'posts/p1/123-file.jpg',
      pinned: false,
      reactions: { '👍': 2 },
      replyCount: 0,
      createdAt: '2026-12-01T10:00:00.000Z',
      lastActivityAt: '2026-12-01T10:00:00.000Z',
    });
    expect(row).toMatchObject({
      id: 'p1',
      title: 't',
      text: 'b',
      image_url: null,
      storage_path: 'posts/p1/123-file.jpg',
      reply_count: 0,
      created_at: '2026-12-01T10:00:00.000Z',
    });
  });

  it('serializes JSONB columns exactly once for database parameters', () => {
    const postRow = documentToRow(TABLE_MAPPINGS.posts, {
      id: 'p1',
      title: 't',
      text: 'b',
      reactions: { x: 1 },
    });
    expect(postRow.reactions).toEqual({ x: 1 });
    const postParams = toDatabaseParams(postRow, ['reactions']);
    const postValue = postParams[Object.keys(postRow).indexOf('reactions')];
    expect(postValue).toBe('{"x":1}');
    expect(JSON.parse(postValue as string)).toEqual({ x: 1 });

    const eventRow = documentToRow(TABLE_MAPPINGS.events, {
      id: 'e1',
      title: 'March',
      rsvps: [{ role: 'member', status: 'attending', updatedAt: null }],
    });
    expect(eventRow.rsvps).toEqual([{ role: 'member', status: 'attending', updatedAt: null }]);
    const eventParams = toDatabaseParams(eventRow, ['rsvps']);
    const eventValue = eventParams[Object.keys(eventRow).indexOf('rsvps')];
    expect(JSON.parse(eventValue as string)).toHaveLength(1);
  });

  it('maps reply rows with their parent post id', () => {
    const row = documentToRow(TABLE_MAPPINGS.post_replies, {
      id: 'r1',
      postId: 'p1',
      sender: 'Member',
      text: 'reply',
      createdAt: '2026-12-01T10:00:00.000Z',
    });
    expect(row.post_id).toBe('p1');
    expect(row.sender).toBe('Member');
  });

  it('drops unknown fields instead of importing them', () => {
    // A hostile or stale document cannot smuggle unexpected columns into the
    // target database; only mapped fields survive.
    const row = documentToRow(TABLE_MAPPINGS.messages, {
      id: 'm1',
      sender: 'Member',
      text: 'hi',
      encrypted: false,
      evilColumn: 'nope',
    });
    expect(Object.keys(row)).not.toContain('evilColumn');
  });
});

describe('TABLE_MAPPINGS completeness', () => {
  it('covers every collection scheduled for migration', () => {
    // internal_login_rate_limits is deliberately absent (disposable data).
    const expected = [
      'posts', 'post_replies', 'messages', 'events', 'products',
      'galleryAssets', 'aiAgents', 'reports', 'report_audit',
      'communityAgreementAcceptances',
    ];
    for (const name of expected) {
      expect(TABLE_MAPPINGS[name], `${name} mapping`).toBeDefined();
    }
    expect(TABLE_MAPPINGS.internal_login_rate_limits).toBeUndefined();
  });
});
