/**
 * Pure transform helpers for the Firestore -> Postgres migration.
 * No I/O here so the unit tests can exercise every rule directly.
 */

/**
 * Recursively converts Firestore Timestamp-like values (anything with a
 * toDate() function, e.g. admin Timestamp instances or their JSON form) into
 * ISO-8601 strings so the NDJSON export is stable and human-inspectable.
 */
export function flattenTimestamps(value) {
  if (value === null || value === undefined) return value;
  if (typeof value === 'object' && typeof value.toDate === 'function') {
    return value.toDate().toISOString();
  }
  if (Array.isArray(value)) return value.map((entry) => flattenTimestamps(entry));
  if (typeof value === 'object') {
    const out = {};
    for (const [key, entry] of Object.entries(value)) out[key] = flattenTimestamps(entry);
    return out;
  }
  return value;
}

/** Internal post field that must never leave the server boundary. */
export const POST_INTERNAL_FIELDS = ['storageOwnerHash'];

/**
 * Columns that map directly from document fields to schema columns, per table.
 * JSON fields keep their document shape; timestamps are already ISO strings
 * after flattenTimestamps.
 */
export const TABLE_MAPPINGS = {
  posts: {
    table: 'posts',
    idKey: 'id',
    columns: {
      title: 'title',
      text: 'text',
      category: 'category',
      imageUrl: 'image_url',
      storagePath: 'storage_path',
      storageOwnerHash: 'storage_owner_hash',
      pinned: 'pinned',
      reactions: 'reactions',
      replyCount: 'reply_count',
      createdAt: 'created_at',
      lastActivityAt: 'last_activity_at',
    },
    jsonColumns: ['reactions'],
  },
  post_replies: {
    table: 'post_replies',
    idKey: 'id',
    columns: {
      postId: 'post_id',
      sender: 'sender',
      text: 'text',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  messages: {
    table: 'messages',
    idKey: 'id',
    columns: {
      sender: 'sender',
      text: 'text',
      encrypted: 'encrypted',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  events: {
    table: 'events',
    idKey: 'id',
    columns: {
      title: 'title',
      date: 'date',
      time: 'time',
      location: 'location',
      description: 'description',
      archived: 'archived',
      rsvps: 'rsvps',
      createdAt: 'created_at',
    },
    jsonColumns: ['rsvps'],
  },
  products: {
    table: 'products',
    idKey: 'id',
    columns: {
      name: 'name',
      description: 'description',
      price: 'price',
      imageUrl: 'image_url',
      storagePath: 'storage_path',
      category: 'category',
      stock: 'stock',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  galleryAssets: {
    table: 'gallery_assets',
    idKey: 'id',
    columns: {
      title: 'title',
      description: 'description',
      collection: 'collection',
      category: 'category',
      imageUrl: 'image_url',
      storagePath: 'storage_path',
      contentType: 'content_type',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  aiAgents: {
    table: 'ai_agents',
    idKey: 'id',
    columns: {
      name: 'name',
      description: 'description',
      systemPrompt: 'system_prompt',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  reports: {
    table: 'reports',
    idKey: 'id',
    columns: {
      targetType: 'target_type',
      targetId: 'target_id',
      parentPostId: 'parent_post_id',
      reason: 'reason',
      details: 'details',
      status: 'status',
      resolutionNotes: 'resolution_notes',
      reporterRole: 'reporter_role',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  report_audit: {
    table: 'report_audit',
    idKey: 'id',
    columns: {
      reportId: 'report_id',
      action: 'action',
      actorRole: 'actor_role',
      createdAt: 'created_at',
    },
    jsonColumns: [],
  },
  communityAgreementAcceptances: {
    table: 'community_agreement_acceptances',
    idKey: 'id',
    columns: {
      role: 'role',
      accepted: 'accepted',
      acceptedAt: 'accepted_at',
      agreementVersion: 'agreement_version',
    },
    jsonColumns: [],
  },
};

/**
 * Converts one exported document into a Postgres row object.
 * Returns null for fields that are absent; unknown fields are dropped so the
 * import cannot smuggle unexpected columns into the target database.
 */
export function documentToRow(mapping, doc) {
  const row = { [mapping.idKey === 'id' ? 'id' : mapping.idKey]: doc.id };
  for (const [docField, column] of Object.entries(mapping.columns)) {
    const value = doc[docField];
    if (value === undefined) {
      row[column] = null;
      continue;
    }
    row[column] = mapping.jsonColumns.includes(docField)
      ? JSON.stringify(value ?? {})
      : value;
  }
  return row;
}

/**
 * Builds the NDJSON row for a document, flattening timestamps first and
 * stripping internal fields that must never enter the export files.
 */
export function documentToExport(mapping, id, data) {
  const flattened = flattenTimestamps(data);
  const doc = { id, ...flattened };
  const exported = { ...doc };
  for (const field of POST_INTERNAL_FIELDS) delete exported[field];
  // storageOwnerHash is required by delete protection, so it is exported to a
  // separately-encrypted location by the operator; the NDJSON carries a marker
  // only. The import script restores it from that location.
  if (mapping === TABLE_MAPPINGS.posts && flattened.storageOwnerHash) {
    exported.storageOwnerHash = '__REDACTED_SEE_MANIFEST__';
  }
  return exported;
}
