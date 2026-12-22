#!/usr/bin/env node
/**
 * Phase 2 export: every migrated Firestore collection -> NDJSON (one JSON
 * document per line), plus a storage manifest. IDs, timestamps (ISO), and all
 * content fields are preserved. `posts.storageOwnerHash` is redacted from the
 * NDJSON (it is an ownership HMAC); when posts carry real hashes, they are
 * written to an encrypted side-manifest `owner-hashes.json.enc` instead — set
 * OWNER_HASH_PASSPHRASE to enable it, and keep the passphrase with the other
 * migration secrets. The storage manifest records each object's name/bytes/md5
 * so the post-import verification can compare byte sizes exactly.
 *
 * Read-only against Firestore/Storage; writes only to the local export dir.
 *
 * Usage:
 *   node scripts/migration/export-firestore.mjs --out-dir <dir>
 */
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { initializeApp, cert } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';
import { encryptOwnerHashes } from './owner-hashes.mjs';
import { TABLE_MAPPINGS, documentToExport } from './transforms.mjs';

async function exportCollection(db, name, outDir) {
  const mapping = TABLE_MAPPINGS[name];
  const snap = await db.collection(name).get();
  const lines = snap.docs.map((doc) =>
    JSON.stringify(mapping ? documentToExport(mapping, doc.id, doc.data()) : { id: doc.id, ...doc.data() }),
  );
  writeFileSync(join(outDir, `${name}.ndjson`), lines.length ? lines.join('\n') + '\n' : '');
  const ownerHashes = {};
  if (name === 'posts') {
    for (const doc of snap.docs) {
      const hash = doc.data().storageOwnerHash;
      if (typeof hash === 'string' && hash) ownerHashes[doc.id] = hash;
    }
  }
  return { count: snap.size, ownerHashes };
}

async function exportSubcollections(db, parentName, childName, outDir) {
  const mapping = TABLE_MAPPINGS[childName];
  const parents = await db.collection(parentName).select().get();
  let count = 0;
  const lines = [];
  for (const parent of parents.docs) {
    const child = await parent.ref.collection(childName).get();
    for (const doc of child.docs) {
      const data = { ...doc.data() };
      if (childName === 'post_replies') data.postId = parent.id;
      if (childName === 'report_audit') data.reportId = parent.id;
      lines.push(
        JSON.stringify(mapping ? documentToExport(mapping, doc.id, data) : { id: doc.id, ...data }),
      );
      count += 1;
    }
  }
  writeFileSync(join(outDir, childName === 'replies' ? 'post_replies.ndjson' : 'report_audit.ndjson'), lines.length ? lines.join('\n') + '\n' : '');
  return count;
}

async function main() {
  const outIndex = process.argv.indexOf('--out-dir');
  const outDir = outIndex > -1 ? process.argv[outIndex + 1] : null;
  if (!outDir) {
    console.error('Usage: node scripts/migration/export-firestore.mjs --out-dir <dir>');
    process.exit(1);
  }
  mkdirSync(outDir, { recursive: true });

  const { FIREBASE_PROJECT_ID, FIREBASE_CLIENT_EMAIL, FIREBASE_PRIVATE_KEY } = process.env;
  if (!FIREBASE_PROJECT_ID || !FIREBASE_CLIENT_EMAIL || !FIREBASE_PRIVATE_KEY) {
    console.error('Missing FIREBASE_* env vars.');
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

  const manifest = { generatedAt: new Date().toISOString(), counts: {} };
  const ownerHashes = {};
  for (const name of Object.keys(TABLE_MAPPINGS).filter((n) => !n.includes('_'))) {
    const result = await exportCollection(db, name, outDir);
    manifest.counts[name] = result.count;
    Object.assign(ownerHashes, result.ownerHashes);
    console.error(`${name}: ${result.count}`);
  }
  manifest.counts.post_replies = await exportSubcollections(db, 'posts', 'replies', outDir);
  console.error(`post_replies: ${manifest.counts.post_replies}`);
  manifest.counts.report_audit = await exportSubcollections(db, 'reports', 'audit', outDir);
  console.error(`report_audit: ${manifest.counts.report_audit}`);

  if (Object.keys(ownerHashes).length > 0) {
    const passphrase = process.env.OWNER_HASH_PASSPHRASE;
    if (passphrase) {
      const ownerManifestPath = join(outDir, 'owner-hashes.json.enc');
      writeFileSync(ownerManifestPath, encryptOwnerHashes(ownerHashes, passphrase), { mode: 0o600 });
      console.error(
        `owner hashes: ${Object.keys(ownerHashes).length} post(s) -> ${ownerManifestPath} ` +
          '(keep secret; import with --owner-hash-manifest and OWNER_HASH_PASSPHRASE)',
      );
    } else {
      console.error(
        `warning: ${Object.keys(ownerHashes).length} post(s) have storageOwnerHash values but ` +
          'OWNER_HASH_PASSPHRASE is unset, so no encrypted owner-hash manifest was written. ' +
          'Re-run the export with it set to preserve them; otherwise they import as NULL.',
      );
    }
  }

  const bucketName = process.env.NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET;
  if (bucketName) {
    const [files] = await getStorage().bucket(bucketName).getFiles({ autoPaginate: true });
    manifest.storage = {
      bucket: bucketName,
      fileCount: files.length,
      files: files.map((f) => ({
        name: f.name,
        bytes: Number(f.metadata.size ?? 0),
        md5: f.metadata.md5Hash ?? null,
        contentType: f.metadata.contentType ?? null,
      })),
    };
    writeFileSync(join(outDir, 'storage-manifest.json'), JSON.stringify(manifest.storage, null, 2));
    console.error(`storage: ${files.length} files`);
  }

  writeFileSync(join(outDir, 'manifest.json'), JSON.stringify(manifest, null, 2));
  console.error(`export complete -> ${outDir}`);
}

main().catch((err) => {
  console.error('export failed:', err);
  process.exit(1);
});
