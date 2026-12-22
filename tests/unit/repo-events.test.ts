import { beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Phase 3 repo-layer tests for events. The repo module must reproduce the
 * exact Firestore semantics the routes relied on before the swap, so the
 * later Postgres swap (docs/migration-plan.md Phase 3) changes storage only
 * — not behavior.
 */

const mocks = vi.hoisted(() => {
  const eventDocRef = {
    id: 'generated-event-id',
    set: vi.fn(),
    update: vi.fn(),
    delete: vi.fn(),
    get: vi.fn(),
  };
  const eventsCollection = {
    doc: vi.fn(() => eventDocRef),
    orderBy: vi.fn(() => eventsCollection),
    limit: vi.fn(() => eventsCollection),
    get: vi.fn(),
  };
  return {
    eventDocRef,
    eventsCollection,
    transaction: { get: vi.fn(), update: vi.fn() },
    getAdminDb: vi.fn(),
  };
});

vi.mock('@/lib/firebase-admin', () => ({
  getAdminDb: mocks.getAdminDb,
}));

vi.mock('firebase-admin/firestore', () => ({
  FieldValue: { serverTimestamp: () => 'SERVER_TIMESTAMP' },
  Timestamp: { fromMillis: (ms: number) => ({ toMillis: () => ms }) },
}));

import {
  createEvent,
  deleteEvent,
  listEvents,
  setEventRsvp,
  updateEvent,
} from '@/lib/repo/events';

function mockDb() {
  const db = {
    collection: vi.fn(() => mocks.eventsCollection),
    runTransaction: (callback: (tx: typeof mocks.transaction) => unknown) =>
      callback(mocks.transaction),
  };
  mocks.getAdminDb.mockReturnValue(db);
  return db;
}

describe('repo events', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.eventsCollection.orderBy.mockReturnValue(mocks.eventsCollection);
    mocks.eventsCollection.limit.mockReturnValue(mocks.eventsCollection);
    mocks.eventsCollection.doc.mockReturnValue(mocks.eventDocRef);
  });

  describe('listEvents', () => {
    it('orders by date ascending and applies the limit', async () => {
      mockDb();
      mocks.eventsCollection.get.mockResolvedValue({
        docs: [
          { id: 'e-1', data: () => ({ title: 'First', date: '2026-01-01' }) },
          { id: 'e-2', data: () => ({ title: 'Second', date: '2026-02-01' }) },
        ],
      });

      const events = await listEvents(25);

      expect(mocks.eventsCollection.orderBy).toHaveBeenCalledWith('date', 'asc');
      expect(mocks.eventsCollection.limit).toHaveBeenCalledWith(25);
      expect(events).toEqual([
        { id: 'e-1', title: 'First', date: '2026-01-01' },
        { id: 'e-2', title: 'Second', date: '2026-02-01' },
      ]);
    });
  });

  describe('createEvent', () => {
    it('writes the exact document shape and returns the reserved id', async () => {
      mockDb();

      const { id } = await createEvent({
        title: 'March',
        date: '2026-04-18',
        time: '12:00',
        location: 'Civic Center',
        description: 'Annual march',
      });

      expect(id).toBe('generated-event-id');
      expect(mocks.eventDocRef.set).toHaveBeenCalledWith({
        title: 'March',
        date: '2026-04-18',
        time: '12:00',
        location: 'Civic Center',
        description: 'Annual march',
        archived: false,
        rsvps: [],
        createdAt: 'SERVER_TIMESTAMP',
      });
    });
  });

  describe('deleteEvent / updateEvent', () => {
    it('delegates to the document ref', async () => {
      mockDb();
      mocks.eventDocRef.delete.mockResolvedValue(undefined);
      mocks.eventDocRef.update.mockResolvedValue(undefined);

      await deleteEvent('e-1');
      await updateEvent('e-1', { archived: true });

      expect(mocks.eventsCollection.doc).toHaveBeenCalledWith('e-1');
      expect(mocks.eventDocRef.delete).toHaveBeenCalledOnce();
      expect(mocks.eventDocRef.update).toHaveBeenCalledWith({ archived: true });
    });
  });

  describe('setEventRsvp', () => {
    it('returns false and writes nothing when the event is missing', async () => {
      mockDb();
      mocks.transaction.get.mockResolvedValue({ exists: false, get: () => undefined });

      const updated = await setEventRsvp('missing', 'member', 'attending');

      expect(updated).toBe(false);
      expect(mocks.transaction.update).not.toHaveBeenCalled();
    });

    it('merges the role entry while converting legacy array RSVPs', async () => {
      mockDb();
      mocks.transaction.get.mockResolvedValue({
        exists: true,
        get: () => [{ attendee: 'admin', status: 'attending', at: 'old-time' }],
      });

      const updated = await setEventRsvp('e-1', 'member', 'attending');

      expect(updated).toBe(true);
      expect(mocks.transaction.update).toHaveBeenCalledWith(mocks.eventDocRef, {
        rsvps: {
          admin: { status: 'attending', updatedAt: 'old-time' },
          member: { status: 'attending', updatedAt: 'SERVER_TIMESTAMP' },
        },
      });
    });

    it('drops legacy entries with unknown roles or statuses', async () => {
      mockDb();
      mocks.transaction.get.mockResolvedValue({
        exists: true,
        get: () => [{ attendee: 'ghost', status: 'attending' }, 'junk'],
      });

      const updated = await setEventRsvp('e-1', 'admin', 'attending');

      expect(updated).toBe(true);
      expect(mocks.transaction.update).toHaveBeenCalledWith(mocks.eventDocRef, {
        rsvps: {
          admin: { status: 'attending', updatedAt: 'SERVER_TIMESTAMP' },
        },
      });
    });
  });
});
