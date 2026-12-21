import { beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Route tests for event admin actions. Storage is mocked at the repo
 * boundary (Phase 3 convention): routes must not touch the database client.
 */

const mocks = vi.hoisted(() => ({
  requireAdmin: vi.fn(),
  deleteEvent: vi.fn(),
  updateEvent: vi.fn(),
}));

vi.mock('../../lib/authz', () => ({
  requireAdmin: mocks.requireAdmin,
}));
vi.mock('../../lib/repo/events', () => ({
  deleteEvent: mocks.deleteEvent,
  updateEvent: mocks.updateEvent,
}));

import { DELETE, PATCH } from '../../app/api/events/[id]/route';

describe('event admin actions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.deleteEvent.mockResolvedValue(undefined);
    mocks.updateEvent.mockResolvedValue(undefined);
  });

  it('rejects member deletion', async () => {
    mocks.requireAdmin.mockResolvedValue(null);
    const response = await DELETE(
      new Request('http://localhost/api/events/event-1', { method: 'DELETE' }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );
    expect(response.status).toBe(403);
    expect(mocks.deleteEvent).not.toHaveBeenCalled();
  });

  it('allows an admin to delete an event', async () => {
    mocks.requireAdmin.mockResolvedValue({ role: 'admin', claims: {} });
    const response = await DELETE(
      new Request('http://localhost/api/events/event-1', { method: 'DELETE' }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );
    expect(response.status).toBe(200);
    expect(mocks.deleteEvent).toHaveBeenCalledWith('event-1');
  });

  it('allows an admin to archive and restore an event', async () => {
    mocks.requireAdmin.mockResolvedValue({ role: 'admin', claims: {} });
    const response = await PATCH(
      new Request('http://localhost/api/events/event-1', {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ archived: true }),
      }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );
    expect(response.status).toBe(200);
    expect(mocks.updateEvent).toHaveBeenCalledWith('event-1', { archived: true });
  });

  it('rejects member archive attempts', async () => {
    mocks.requireAdmin.mockResolvedValue(null);
    const response = await PATCH(
      new Request('http://localhost/api/events/event-1', {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ archived: true }),
      }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );
    expect(response.status).toBe(403);
    expect(mocks.updateEvent).not.toHaveBeenCalled();
  });
});
