import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  getAdminDb: vi.fn(),
}));

vi.mock('@/lib/firebase-admin', () => ({
  getAdminDb: mocks.getAdminDb,
}));

import { createMessage, listRecentMessages } from '@/lib/repo/messages';

function mockDb() {
  const chain = {
    orderBy: vi.fn(() => chain),
    limit: vi.fn(() => chain),
    get: vi.fn(),
    add: vi.fn(),
  };
  const db = {
    collection: vi.fn(() => chain),
  };
  mocks.getAdminDb.mockReturnValue(db);
  return { db, chain };
}

describe('messages repo', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('listRecentMessages returns newest-first queries reversed to oldest-first', async () => {
    const { chain } = mockDb();
    const get = chain.get;
    get.mockResolvedValue({
      docs: [
        { id: 'm3', data: () => ({ sender: 'Organizer', text: 'newest', encrypted: true, createdAt: { toDate: () => new Date('2026-12-03') } }) },
        { id: 'm2', data: () => ({ sender: 'Member', text: 'mid', encrypted: true, createdAt: { toDate: () => new Date('2026-12-02') } }) },
        { id: 'm1', data: () => ({ sender: 'Member', text: 'oldest', encrypted: false, createdAt: { toDate: () => new Date('2026-12-01') } }) },
      ],
    });
    const messages = await listRecentMessages(100);
    expect(messages.map((m) => m.id)).toEqual(['m1', 'm2', 'm3']);
    expect(messages[0].sender).toBe('Member');
    expect(messages[2].sender).toBe('Organizer');
    // Timestamps pass through untouched; display formatting stays in the route.
    expect(messages[0].createdAt).toBeDefined();
  });

  it('listRecentMessages normalizes malformed sender/text defensively', async () => {
    const { chain } = mockDb();
    const get = chain.get;
    get.mockResolvedValue({
      docs: [{ id: 'mx', data: () => ({ sender: 42, text: null }) }],
    });
    const messages = await listRecentMessages(10);
    expect(messages[0]).toMatchObject({ id: 'mx', sender: 'Member', text: '', encrypted: false });
  });

  it('createMessage writes sender, ciphertext flag, and server timestamp', async () => {
    const { chain } = mockDb();
    chain.add.mockResolvedValue({ id: 'm9' });
    const result = await createMessage({ sender: 'Member', text: 'ciphertext', encrypted: true });
    expect(result).toEqual({ id: 'm9' });
    expect(chain.add).toHaveBeenCalledWith(expect.objectContaining({
      sender: 'Member',
      text: 'ciphertext',
      encrypted: true,
      createdAt: expect.anything(),
    }));
  });
});
