#!/usr/bin/env node
/**
 * Phase 2 pre-flight: read-only counts of every Firestore collection and
 * Storage bucket file, written as a JSON manifest for docs/migration-plan.md.
 *
 * Requires the same server env vars the app already uses:
 *   FIREBASE_PROJECT_ID, FIREBASE_CLIENT_EMAIL, FIREBASE_PRIVATE_KEY
 * and optionally NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET for the Storage census.
 *
 * Usage:
 *   node scripts/migration/preflight-counts.mjs [--out <path>]
 *
 * Read-only by construction: uses only .get() and .getFiles().
 */
import { writeFileSync } from 'node:fs';
import { initializeApp, cert } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';

const COLLECTIONS = [
  'posts',
  'messages',
  'events',
  'products',
  'galleryAssets',
  'aiAgents',
  'reports',
  'communityAgreementAcceptances',
  'internal_login_rate_limits',
];

async function countCollection(db, name) {
  // Subcollection-aware: posts carry a replies subcollection, reports an audit
  // subcollection. Count parents first, then each child path.
  const snap = await db.collection(name).select().get();
  const counts = { [name]: snap.size };
  if (name === 'posts') {
    let replies = 0;
    for (const doc of snap.docs) {
      const child = await doc.ref.collection('replies').select().get();
      replies += child.size;
    }
    counts.post_replies = replies;
  }
  if (name === 'reports') {
    let audit = 0;
    for (const doc of snap.docs) {
      const child = await doc.ref.collection('audit').select().get();
      audit += child.size;
    }
    counts.report_audit = audit;
  }
  return counts;
}

async function main() {
  const outIndex = process.argv.indexOf('--out');
  const outPath = outIndex > -1 ? process.argv[outIndex + 1] : null;

  const { FIREBASE_PROJECT_ID, FIREBASE_CLIENT_EMAIL, FIREBASE_PRIVATE_KEY } = process.env;
  if (!FIREBASE_PROJECT_ID || !FIREBASE_CLIENT_EMAIL || !FIREBASE_PRIVATE_KEY) {
    console.error('Missing FIREBASE_PROJECT_ID / FIREBASE_CLIENT_EMAIL / FIREBASE_PRIVATE_KEY.');
    process.exit(1);
  }

  initializeApp({
    credential: cert({
      projectId: FIREBASE_PROJECT_ID,
      clientEmail: FIREBASE_CLIENT_EMAIL,
      privateKey: FIREBASE_PRIVATE_KEY.replace(/\\n/g, '\n'),
    }),
  });
  const db = getFirestore();

  const manifest = {
    generatedAt: new Date().toISOString(),
    projectId: FIREBASE_PROJECT_ID,
    collections: {},
    storage: { fileCount: 0, totalBytes: 0 },
  };

  for (const name of COLLECTIONS) {
    const counts = await countCollection(db, name);
    Object.assign(manifest.collections, counts);
    console.error(`counted ${name}: ${counts[name]}`);
  }

  const bucketName = process.env.NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET;
  if (bucketName) {
    const [files] = await getStorage().bucket(bucketName).getFiles({ autoPaginate: true });
    manifest.storage.fileCount = files.length;
    manifest.storage.totalBytes = files.reduce((sum, f) => sum + Number(f.metadata.size ?? 0), 0);
    manifest.storage.files = files.map((f) => ({
      name: f.name,
      bytes: Number(f.metadata.size ?? 0),
      md5: f.metadata.md5Hash ?? null,
      contentType: f.metadata.contentType ?? null,
    }));
    console.error(`counted storage: ${files.length} files`);
  }

  const json = JSON.stringify(manifest, null, 2);
  if (outPath) {
    writeFileSync(outPath, json);
    console.error(`manifest written to ${outPath}`);
  } else {
    console.log(json);
  }
}

main().catch((err) => {
  console.error('pre-flight failed:', err);
  process.exit(1);
});
