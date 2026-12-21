import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  requireAdmin: vi.fn(),
  deletePostWithReplies: vi.fn(),
  deleteStorageObject: vi.fn(),
  isPostStoragePath: vi.fn(),
}));

vi.mock('../../lib/authz', () => ({
  requireAdmin: mocks.requireAdmin,
}));
vi.mock('../../lib/repo/posts', () => ({
  deletePostWithReplies: mocks.deletePostWithReplies,
}));
vi.mock('../../lib/storage-cleanup', () => ({
  deleteStorageObject: mocks.deleteStorageObject,
}));
vi.mock('../../lib/post-storage', () => ({
  isPostStoragePath: mocks.isPostStoragePath,
}));

import { DELETE } from '../../app/api/posts/[id]/route';

describe('DELETE /api/posts/[id]', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.isPostStoragePath.mockReturnValue(false);
  });

  it('rejects member sessions', async () => {
    mocks.requireAdmin.mockResolvedValue(null);

    const response = await DELETE(
      new Request('http://localhost/api/posts/post-1', { method: 'DELETE' }),
      { params: Promise.resolve({ id: 'post-1' }) },
    );

    expect(response.status).toBe(403);
    expect(mocks.deletePostWithReplies).not.toHaveBeenCalled();
  });

  it('allows admin deletion and removes replies with the post', async () => {
    mocks.requireAdmin.mockResolvedValue({ role: 'admin', claims: {} });
    mocks.deletePostWithReplies.mockResolvedValue({ storagePath: 'posts/post-1/123-x.jpg' });
    mocks.isPostStoragePath.mockReturnValue(true);

    const response = await DELETE(
      new Request('http://localhost/api/posts/post-1', { method: 'DELETE' }),
      { params: Promise.resolve({ id: 'post-1' }) },
    );

    expect(response.status).toBe(200);
    expect(mocks.deletePostWithReplies).toHaveBeenCalledOnce();
    // Storage object removal only happens for paths scoped to this post.
    expect(mocks.deleteStorageObject).toHaveBeenCalledWith('posts/post-1/123-x.jpg');
  });

  it('deletes nothing from storage when the path is not owned by the post', async () => {
    mocks.requireAdmin.mockResolvedValue({ role: 'admin', claims: {} });
    mocks.deletePostWithReplies.mockResolvedValue({ storagePath: 'other/thing.jpg' });
    mocks.isPostStoragePath.mockReturnValue(false);

    const response = await DELETE(
      new Request('http://localhost/api/posts/post-1', { method: 'DELETE' }),
      { params: Promise.resolve({ id: 'post-1' }) },
    );

    expect(response.status).toBe(200);
    expect(mocks.deleteStorageObject).not.toHaveBeenCalled();
  });
});
