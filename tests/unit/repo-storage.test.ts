import { beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Unit tests for the storage repo layer (Phase 4). The repo module is the
 * only storage-aware code; these tests pin its contract to the exact Firebase
 * Storage semantics the routes previously exercised inline.
 */

const mocks = vi.hoisted(() => ({
  getAdminStorage: vi.fn(),
}));

vi.mock('../../lib/firebase-admin', () => ({
  getAdminStorage: mocks.getAdminStorage,
}));

import {
  deleteObject,
  downloadObject,
  objectMetadata,
  saveObject,
} from '../../lib/repo/storage';

function fileChain() {
  return { save: vi.fn(), exists: vi.fn(), getMetadata: vi.fn(), download: vi.fn(), delete: vi.fn() };
}

describe('repo/storage', () => {
  let chain: ReturnType<typeof fileChain>;

  beforeEach(() => {
    vi.clearAllMocks();
    chain = fileChain();
    mocks.getAdminStorage.mockReturnValue({ bucket: () => ({ file: () => chain }) });
  });

  describe('saveObject', () => {
    it('saves with the given content type and non-resumable upload', async () => {
      const buffer = Buffer.from('hello');
      await saveObject('posts/p1/123-photo.jpg', buffer, 'image/jpeg');

      expect(chain.save).toHaveBeenCalledWith(buffer, {
        metadata: { contentType: 'image/jpeg' },
        resumable: false,
      });
    });

    it('propagates Storage errors so callers keep their cleanup path', async () => {
      const error = new Error('Storage unavailable');
      chain.save.mockRejectedValue(error);

      await expect(saveObject('posts/p1/1-a.jpg', Buffer.from('x'), 'image/png')).rejects.toBe(error);
    });
  });

  describe('objectMetadata', () => {
    it('returns null when the object does not exist (404 contract)', async () => {
      chain.exists.mockResolvedValue([false]);

      await expect(objectMetadata('posts/p1/1-a.jpg')).resolves.toBeNull();
      expect(chain.getMetadata).not.toHaveBeenCalled();
    });

    it('returns size and contentType from the stored metadata', async () => {
      chain.exists.mockResolvedValue([true]);
      chain.getMetadata.mockResolvedValue([{ size: '123', contentType: 'application/pdf' }]);

      await expect(objectMetadata('archive/file.pdf')).resolves.toEqual({
        size: 123,
        contentType: 'application/pdf',
      });
    });

    it('defaults a missing contentType to an empty string', async () => {
      chain.exists.mockResolvedValue([true]);
      chain.getMetadata.mockResolvedValue([{ size: '5' }]);

      await expect(objectMetadata('archive/file.pdf')).resolves.toEqual({
        size: 5,
        contentType: '',
      });
    });
  });

  describe('downloadObject', () => {
    it('returns a fresh Uint8Array copy of the contents', async () => {
      const stored = new Uint8Array(new ArrayBuffer(3));
      stored.set([1, 2, 3]);
      chain.download.mockResolvedValue([stored]);

      const result = await downloadObject('posts/p1/1-a.jpg');
      expect([...result]).toEqual([1, 2, 3]);
      // Mutating the result must not touch the stored buffer.
      result[0] = 9;
      expect([...stored]).toEqual([1, 2, 3]);
    });
  });

  describe('deleteObject', () => {
    it('propagates Storage errors so callers can retain the metadata for retry', async () => {
      const error = new Error('Storage unavailable');
      mocks.getAdminStorage.mockImplementation(() => {
        throw error;
      });

      await expect(deleteObject('posts/image.jpg')).rejects.toBe(error);
    });

    it('does nothing when no Storage path is present', async () => {
      await deleteObject(undefined);
      await deleteObject('');
      await deleteObject('   ');
      expect(mocks.getAdminStorage).not.toHaveBeenCalled();
    });

    it('deletes with ignoreNotFound so already-gone objects are success', async () => {
      chain.delete.mockResolvedValue(undefined);

      await deleteObject('posts/p1/1-a.jpg');
      expect(chain.delete).toHaveBeenCalledWith({ ignoreNotFound: true });
    });
  });
});
