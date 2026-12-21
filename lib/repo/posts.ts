/**
 * Data-access layer for posts and their replies (Migration Plan Phase 1).
 *
 * This module is the ONLY place that should know how posts are stored. Routes
 * call these functions instead of touching the database client directly, so
 * the storage engine can be swapped (Firestore -> Postgres, see
 * docs/migration-plan.md) without changing route logic or HTTP contracts.
 *
 * Semantics mirror the current Firestore implementation exactly:
 *   * Post IDs are generated up front so upload paths can be scoped to the
 *     post before the document is written.
 *   * Reply creation is transactional with the post's replyCount/lastActivityAt
 *     update, and fails when the post no longer exists.
 *   * Deleting a post also deletes its replies (Firestore does not cascade).
 *   * `storageOwnerHash` is an internal upload-ownership HMAC: it must never
 *     leave this module toward a response.
 */

import { FieldValue, type QueryDocumentSnapshot } from 'firebase-admin/firestore';
import { getAdminDb } from '../firebase-admin';

export type PostDoc = Record<string, unknown> & { id: string };

export type CreatePostInput = {
  title: string;
  text: string;
  category: string;
  imageUrl: string | null;
  storagePath: string | null;
};

export type CreateReplyInput = {
  text: string;
  sender: string;
};

/** Reserves a post ID without writing anything (mirrors Firestore doc().id). */
export function newPostId(): string {
  return getAdminDb().collection('posts').doc().id;
}

export async function createPost(id: string, input: CreatePostInput): Promise<void> {
  await getAdminDb().collection('posts').doc(id).set({
    title: input.title,
    text: input.text,
    category: input.category,
    imageUrl: input.imageUrl,
    storagePath: input.storagePath,
    pinned: false,
    reactions: {},
    replyCount: 0,
    createdAt: FieldValue.serverTimestamp(),
    lastActivityAt: FieldValue.serverTimestamp(),
  });
}

/** Returns posts newest-first. Internal ownership hash is stripped here. */
export async function listRecentPosts(limit: number): Promise<PostDoc[]> {
  const snap = await getAdminDb()
    .collection('posts')
    .orderBy('createdAt', 'desc')
    .limit(limit)
    .get();
  return snap.docs.map((doc: QueryDocumentSnapshot) => {
    const post: PostDoc = { id: doc.id, ...doc.data() };
    delete post.storageOwnerHash;
    return post;
  });
}

export async function getPost(id: string): Promise<PostDoc | null> {
  const doc = await getAdminDb().collection('posts').doc(id).get();
  if (!doc.exists) return null;
  const post: PostDoc = { id: doc.id, ...doc.data() };
  delete post.storageOwnerHash;
  return post;
}

/**
 * Returns the post's raw storagePath (for caller-side ownership validation and
 * object deletion) and deletes the post together with its replies.
 */
export async function deletePostWithReplies(
  id: string,
): Promise<{ storagePath: unknown } | null> {
  const db = getAdminDb();
  const postRef = db.collection('posts').doc(id);
  const postDoc = await postRef.get();
  if (!postDoc.exists) return null;
  const storagePath = postDoc.data()?.storagePath;
  // Firestore does not cascade subcollections; remove replies with their post.
  const replies = await postRef.collection('replies').listDocuments();
  await Promise.all(replies.map((reply) => reply.delete()));
  await postRef.delete();
  return { storagePath };
}

export async function updatePost(
  id: string,
  updates: Record<string, unknown>,
): Promise<void> {
  await getAdminDb().collection('posts').doc(id).update(updates);
}

export async function listReplies(postId: string): Promise<PostDoc[]> {
  const snap = await getAdminDb()
    .collection('posts')
    .doc(postId)
    .collection('replies')
    .orderBy('createdAt', 'asc')
    .get();
  return snap.docs.map((doc: QueryDocumentSnapshot) => ({
    id: doc.id,
    ...doc.data(),
  }));
}

/**
 * Deletes a reply and decrements the post's replyCount in one transaction.
 * Returns false when the reply no longer exists (current 404 behavior).
 */
export async function deleteReply(postId: string, replyId: string): Promise<boolean> {
  const db = getAdminDb();
  const postRef = db.collection('posts').doc(postId);
  const replyRef = postRef.collection('replies').doc(replyId);
  return db.runTransaction(async (transaction) => {
    const reply = await transaction.get(replyRef);
    if (!reply.exists) return false;
    transaction.delete(replyRef);
    transaction.update(postRef, { replyCount: FieldValue.increment(-1) });
    return true;
  });
}

/**
 * Creates a reply and bumps the post's replyCount/lastActivityAt in one
 * transaction. Returns the reply ID, or null when the post no longer exists.
 */
export async function createReply(
  postId: string,
  input: CreateReplyInput,
): Promise<{ id: string } | null> {
  const db = getAdminDb();
  const postRef = db.collection('posts').doc(postId);
  const replyRef = postRef.collection('replies').doc();
  const created = await db.runTransaction(async (transaction) => {
    const post = await transaction.get(postRef);
    if (!post.exists) return false;
    transaction.create(replyRef, {
      text: input.text,
      sender: input.sender,
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.update(postRef, {
      replyCount: FieldValue.increment(1),
      lastActivityAt: FieldValue.serverTimestamp(),
    });
    return true;
  });
  return created ? { id: replyRef.id } : null;
}
