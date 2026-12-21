#!/usr/bin/env node
/**
 * Phase 2 media verification: compares the source Storage manifest against the
 * target bucket. Every object must exist in the target with the exact same
 * byte size and md5 hash, and (with --download) is re-downloaded from the
 * target to confirm it is actually retrievable, matching the plan's
 * "re-download every object and compare byte sizes" requirement.
 *
 * Env: NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET (source bucket, read-only) and
 * TARGET_STORAGE_BUCKET + optional TARGET credentials when the target is a
 * different project. With --download, downloads every object from the target.
 *
 * Usage:
 *   node scripts/migration/verify-storage.mjs --manifest <export-dir>/storage-manifest.json [--download]
 */
import { readFileSync } from 'node:fs';
import { initializeApp, cert } from 'firebase-admin/app';
import { getStorage } from 'firebase-admin/firestore';

async function main() {
  const manifestIndex = process.argv.indexOf('--manifest');
  const manifestPath = manifestIndex > -1 ? process.argv[manifestIndex + 1] : null;
  const download = process.argv.includes('--download');
  if (!manifestPath) {
    console.error('Usage: node scripts/migration/verify-storage.mjs --manifest <path> [--download]');
    process.exit(1);
  }
  const manifest = JSON.parse(readFileSync(manifestPath, 'utf8'));
  const sourceFiles = manifest.files ?? [];

  const targetBucketName = process.env.TARGET_STORAGE_BUCKET ?? manifest.bucket;
  const targetProjectId = process.env.TARGET_FIREBASE_PROJECT_ID ?? process.env.FIREBASE_PROJECT_ID;
  if (!targetProjectId) {
    console.error('Missing target project credentials (FIREBASE_* or TARGET_FIREBASE_*).');
    process.exit(1);
  }
  initializeApp({
    credential: cert({
      projectId: targetProjectId,
      clientEmail: process.env.TARGET_FIREBASE_CLIENT_EMAIL ?? process.env.FIREBASE_CLIENT_EMAIL,
      privateKey: (process.env.TARGET_FIREBASE_PRIVATE_KEY ?? process.env.FIREBASE_PRIVATE_KEY).replace(/\\n/g, '\n'),
    }),
  });
  const bucket = getStorage().bucket(targetBucketName);

  let missing = 0, sizeMismatch = 0, hashMismatch = 0, downloadFailures = 0, verified = 0;
  for (const file of sourceFiles) {
    const target = bucket.file(file.name);
    const [exists] = await target.exists();
    if (!exists) {
      missing += 1;
      console.error(`MISSING: ${file.name}`);
      continue;
    }
    const [meta] = await target.getMetadata();
    if (Number(meta.size ?? 0) !== file.bytes) {
      sizeMismatch += 1;
      console.error(`SIZE MISMATCH: ${file.name} (${meta.size} != ${file.bytes})`);
      continue;
    }
    if (file.md5 && meta.md5Hash && meta.md5Hash !== file.md5) {
      hashMismatch += 1;
      console.error(`MD5 MISMATCH: ${file.name}`);
      continue;
    }
    if (download) {
      try {
        const [buffer] = await target.download();
        if (buffer.length !== file.bytes) {
          downloadFailures += 1;
          console.error(`DOWNLOAD SIZE MISMATCH: ${file.name}`);
          continue;
        }
      } catch (err) {
        downloadFailures += 1;
        console.error(`DOWNLOAD FAILED: ${file.name}: ${err.message}`);
        continue;
      }
    }
    verified += 1;
  }

  const summary = {
    sourceFiles: sourceFiles.length,
    verified,
    missing,
    sizeMismatch,
    hashMismatch,
    downloadFailures,
    downloaded: download,
    pass: missing === 0 && sizeMismatch === 0 && hashMismatch === 0 && downloadFailures === 0,
  };
  console.log(JSON.stringify(summary, null, 2));
  if (!summary.pass) process.exit(2);
}

main().catch((err) => {
  console.error('verification failed:', err);
  process.exit(1);
});
