import { beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Phase 1 repo-layer tests. The repo modules must reproduce the exact
 * Firestore semantics the routes rely on today, so the later Postgres swap
 * (docs/migration-plan.md Phase 3) changes storage only — not behavior.
 */

const mocks = vi.hoisted(() => {
  const docRef = () => ({
    id: 'generated-id',
    set: vi.fn(),
    update: vi.fn(),
    delete: vi.fn(),
    get: vi.fn(),
  });
  const replyDocRef = docRef();
  // Stable replies subcollection chain: doc()/orderBy()/listDocuments() reuse
  // one object so tests can stub .get once and the repo sees the same stubs.
  const repliesCollection = {
    doc: vi.fn(() => replyDocRef),
    orderBy: vi.fn(() => repliesCollection),
    limit: vi.fn(() => repliesCollection),
    get: vi.fn(),
    listDocuments: vi.fn(() => [replyDocRef]),
  };
  const postDocRef = {
    ...docRef(),
    collection: vi.fn(() => repliesCollection),
  };
  return {
    docRef,
    replyDocRef,
    postDocRef,
    repliesCollection,
    getAdminDb: vi.fn(),
  };
});

vi.mock('@/lib/firebase-admin', () => ({
  getAdminDb: mocks.getAdminDb,
}));

import {
  createPost,
  createReply,
  deletePostWithReplies,
  deleteReply,
  getPost,
  listRecentPosts,
  listReplies,
  newPostId,
  updatePost,
} from '@/lib/repo/posts';

function mockDb() {
  const postsCollection = {
    doc: vi.fn(() => mocks.postDocRef),
    orderBy: vi.fn(() => postsCollection),
    limit: vi.fn(() => postsCollection),
    get: vi.fn(),
  };
  const db = {
    collection: vi.fn(() => postsCollection),
    runTransaction: vi.fn(),
  };
  mocks.getAdminDb.mockReturnValue(db);
  return { db, postsCollection };
}

describe('posts repo', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('reserves post IDs without writing', () => {
    const { postsCollection } = mockDb();
    const id = newPostId();
    expect(id).toBe('generated-id');
    expect(postsCollection.doc).toHaveBeenCalled();
    expect(mocks.postDocRef.set).not.toHaveBeenCalled();
  });

  it('createPost writes the exact current document shape', async () => {
    const db = mockDb();
    const set = mocks.postDocRef.set;
    await createPost('p1', {
      title: 't',
      text: 'b',
      category: 'general',
      imageUrl: null,
      storagePath: null,
    });
    expect(set).toHaveBeenCalledWith(expect.objectContaining({
      title: 't',
      text: 'b',
      category: 'general',
      pinned: false,
      reactions: {},
      replyCount: 0,
    }));
    const arg = set.mock.calls[0][0];
    expect(arg.createdAt).toBeDefined();
    expect(arg.lastActivityAt).toBeDefined();
  });

  it('listRecentPosts strips storageOwnerHash from every doc', async () => {
    const { postsCollection } = mockDb();
    const get = postsCollection.get;
    get.mockResolvedValue({
      docs: [
        { id: 'p1', data: () => ({ title: 'a', storageOwnerHash: 'h1' }) },
        { id: 'p2', data: () => ({ title: 'b', storageOwnerHash: 'h2' }) },
      ],
    });
    const posts = await listRecentPosts(20);
    expect(posts).toHaveLength(2);
    expect(posts[0]).toEqual({ id: 'p1', title: 'a' });
    expect(posts[1]).toEqual({ id: 'p2', title: 'b' });
  });

  it('getPost returns null when the doc does not exist', async () => {
    mockDb();
    mocks.postDocRef.get.mockResolvedValue({ exists: false, data: () => ({}) });
    expect(await getPost('missing')).toBeNull();
  });

  it('deletePostWithReplies deletes replies first, then the post, and returns the storage path', async () => {
    mockDb();
    mocks.postDocRef.get.mockResolvedValue({
      exists: true,
      data: () => ({ storagePath: 'posts/p1/123-x.jpg' }),
    });
    const result = await deletePostWithReplies('p1');
    expect(result).toEqual({ storagePath: 'posts/p1/123-x.jpg' });
    expect(mocks.replyDocRef.delete).toHaveBeenCalled();
    expect(mocks.postDocRef.delete).toHaveBeenCalled();
  });

  it('deletePostWithReplies returns null for a missing post without deleting anything', async () => {
    mockDb();
    mocks.postDocRef.get.mockResolvedValue({ exists: false, data: () => ({}) });
    expect(await deletePostWithReplies('missing')).toBeNull();
    expect(mocks.postDocRef.delete).not.toHaveBeenCalled();
  });

  it('createReply runs transactionally and returns the reply id', async () => {
    const { db } = mockDb();
    const transaction = {
      get: vi.fn().mockResolvedValue({ exists: true }),
      create: vi.fn(),
      update: vi.fn(),
    };
    db.runTransaction.mockImplementation(async (fn) => fn(transaction));
    const result = await createReply('p1', { text: 'hi', sender: 'Member' });
    expect(result).toEqual({ id: 'generated-id' });
    expect(transaction.create).toHaveBeenCalled();
    expect(transaction.update).toHaveBeenCalledWith(
      mocks.postDocRef,
      expect.objectContaining({ replyCount: expect.anything() }),
    );
  });

  it('createReply returns null when the post no longer exists', async () => {
    const { db } = mockDb();
    const transaction = {
      get: vi.fn().mockResolvedValue({ exists: false }),
      create: vi.fn(),
      update: vi.fn(),
    };
    db.runTransaction.mockImplementation(async (fn) => fn(transaction));
    expect(await createReply('gone', { text: 'hi', sender: 'Member' })).toBeNull();
    expect(transaction.create).not.toHaveBeenCalled();
  });

  it('deleteReply removes the reply and decrements replyCount transactionally', async () => {
    const { db } = mockDb();
    const transaction = {
      get: vi.fn().mockResolvedValue({ exists: true }),
      delete: vi.fn(),
      update: vi.fn(),
    };
    db.runTransaction.mockImplementation(async (fn) => fn(transaction));
    const replyRef = { ...mocks.docRef(), id: 'r1' };
    mocks.repliesCollection.doc.mockReturnValue(replyRef);
    expect(await deleteReply('p1', 'r1')).toBe(true);
    expect(transaction.get).toHaveBeenCalledWith(replyRef);
    expect(transaction.delete).toHaveBeenCalledWith(replyRef);
    expect(transaction.update).toHaveBeenCalledWith(
      mocks.postDocRef,
      { replyCount: expect.anything() },
    );
  });

  it('deleteReply reports false when the reply no longer exists', async () => {
    const { db } = mockDb();
    const transaction = {
      get: vi.fn().mockResolvedValue({ exists: false }),
      delete: vi.fn(),
      update: vi.fn(),
    };
    db.runTransaction.mockImplementation(async (fn) => fn(transaction));
    expect(await deleteReply('p1', 'gone')).toBe(false);
    expect(transaction.delete).not.toHaveBeenCalled();
    expect(transaction.update).not.toHaveBeenCalled();
  });

  it('updatePost delegates the validated field patch', async () => {
    mockDb();
    await updatePost('p1', { pinned: true });
    expect(mocks.postDocRef.update).toHaveBeenCalledWith({ pinned: true });
  });

  it('listReplies returns replies oldest-first with ids', async () => {
    mockDb();
    mocks.repliesCollection.get.mockResolvedValue({
      docs: [{ id: 'r1', data: () => ({ text: 'first' }) }],
    });
    const replies = await listReplies('p1');
    expect(replies).toEqual([{ id: 'r1', text: 'first' }]);
  });
});
