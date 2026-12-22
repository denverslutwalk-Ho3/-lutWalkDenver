import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  requireMemberOrAdmin: vi.fn(),
  newPostId: vi.fn(),
  createPost: vi.fn(),
  listRecentPosts: vi.fn(),
  getAdminStorage: vi.fn(),
}));

vi.mock('../../lib/authz', () => ({
  requireMemberOrAdmin: mocks.requireMemberOrAdmin,
}));
vi.mock('../../lib/repo/posts', () => ({
  newPostId: mocks.newPostId,
  createPost: mocks.createPost,
  listRecentPosts: mocks.listRecentPosts,
  getPost: vi.fn(),
}));
vi.mock('../../lib/firebase-admin', () => ({
  getAdminStorage: mocks.getAdminStorage,
}));

import { GET, POST } from '../../app/api/posts/route';

function jsonRequest(body: unknown) {
  return new Request('http://localhost/api/posts', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify(body),
  });
}

describe('POST /api/posts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.requireMemberOrAdmin.mockResolvedValue({ role: 'member', claims: {} });
    mocks.newPostId.mockReturnValue('reserved-id');
    mocks.createPost.mockResolvedValue(undefined);
  });

  it('creates a post through the repo with the reserved id', async () => {
    const response = await POST(jsonRequest({ title: 'Hello', text: 'Body', category: 'general' }));

    expect(response.status).toBe(201);
    const payload = await response.json();
    expect(payload).toEqual({ id: 'reserved-id' });
    expect(mocks.createPost).toHaveBeenCalledWith('reserved-id', {
      title: 'Hello',
      text: 'Body',
      category: 'general',
      imageUrl: null,
      storagePath: null,
    });
  });

  it('rejects client-supplied storage paths before touching the repo', async () => {
    const response = await POST(jsonRequest({ title: 'x', text: 'y', storagePath: 'posts/evil' }));

    expect(response.status).toBe(400);
    expect(mocks.createPost).not.toHaveBeenCalled();
  });

  it('rejects invalid titles without creating anything', async () => {
    const response = await POST(jsonRequest({ title: '', text: 'Body' }));

    expect(response.status).toBe(400);
    expect(mocks.createPost).not.toHaveBeenCalled();
    expect(mocks.newPostId).not.toHaveBeenCalled();
  });

  it('rejects unknown categories', async () => {
    const response = await POST(jsonRequest({ title: 't', text: 'b', category: 'not-a-category' }));

    expect(response.status).toBe(400);
    expect(mocks.createPost).not.toHaveBeenCalled();
  });
});

describe('GET /api/posts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.requireMemberOrAdmin.mockResolvedValue({ role: 'member', claims: {} });
  });

  it('returns repo results with categories normalized', async () => {
    // The repo guarantees storageOwnerHash is stripped before results reach
    // the route (asserted in repo-posts.test.ts), so the mock models that
    // contract: no internal fields in repo output.
    mocks.listRecentPosts.mockResolvedValue([
      { id: 'p1', title: 'a', text: 'x', category: 'nonexistent-cat' },
      { id: 'p2', title: 'b', text: 'y', category: 'general' },
    ]);

    const response = await GET(new Request('http://localhost/api/posts'));
    const payload = await response.json();

    expect(response.status).toBe(200);
    expect(payload.posts[0].category).toBe('general');
    expect(payload.posts[0].storageOwnerHash).toBeUndefined();
    expect(mocks.listRecentPosts).toHaveBeenCalledWith(20);
  });

  it('filters by category after normalization', async () => {
    mocks.listRecentPosts.mockResolvedValue([
      { id: 'p1', title: 'a', text: 'x', category: 'general' },
      { id: 'p2', title: 'b', text: 'y', category: 'events' },
    ]);

    const response = await GET(new Request('http://localhost/api/posts?category=events'));
    const payload = await response.json();

    expect(payload.posts).toHaveLength(1);
    expect(payload.posts[0].id).toBe('p2');
  });
});
