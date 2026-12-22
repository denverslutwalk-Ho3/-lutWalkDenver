/**
 * Repo layer for storage objects (Phase 4 of the Firebase-to-Postgres
 * migration, per docs/migration-plan.md).
 *
 * This is the only module allowed to know how files are stored. Routes call
 * these functions; they never touch a storage client. The function shapes
 * mirror the current Firebase Storage semantics exactly so the routes'
 * behaviour — including validation order and failure modes — is unchanged.
 *
 * Path ownership stays the caller's responsibility: routes keep validating
 * path scoping (lib/post-storage.ts, lib/upload-constraints.ts) before asking
 * this module to act.
 */

import { getAdminStorage } from '../firebase-admin';

export type StorageObjectMetadata = {
  size: number;
  contentType: string;
};

/** Mirrors `file.save(buffer, { metadata: { contentType }, resumable: false })`. */
export async function saveObject(
  storagePath: string,
  contents: Buffer,
  contentType: string,
): Promise<void> {
  await getAdminStorage()
    .bucket()
    .file(storagePath)
    .save(contents, {
      metadata: { contentType },
      resumable: false,
    });
}

/**
 * Mirrors `const [metadata] = await file.getMetadata()` reduced to the two
 * fields the authenticated media route reads. Returns null when the object
 * does not exist so callers can keep their 404 contract.
 */
export async function objectMetadata(storagePath: string): Promise<StorageObjectMetadata | null> {
  const fileRef = getAdminStorage().bucket().file(storagePath);
  const [exists] = await fileRef.exists();
  if (!exists) {
    return null;
  }
  const [metadata] = await fileRef.getMetadata();
  return {
    size: Number(metadata.size),
    contentType: metadata.contentType ?? '',
  };
}

/**
 * Mirrors `const [contents] = await file.download()` with the same
 * Uint8Array copy the storage route performs before responding.
 */
export async function downloadObject(storagePath: string): Promise<Uint8Array<ArrayBuffer>> {
  const [contents] = await getAdminStorage().bucket().file(storagePath).download();
  const body = new Uint8Array(new ArrayBuffer(contents.length));
  body.set(contents);
  return body;
}

/**
 * Deletes a storage object, treating "already gone" as success.
 * Mirrors lib/storage-cleanup.ts: no-op for missing/blank paths, propagates
 * client-initialization and Storage errors so callers can retain metadata
 * for retry.
 */
export async function deleteObject(storagePath: unknown): Promise<void> {
  if (typeof storagePath !== 'string' || !storagePath.trim()) return;

  await getAdminStorage()
    .bucket()
    .file(storagePath.trim())
    .delete({ ignoreNotFound: true });
}
