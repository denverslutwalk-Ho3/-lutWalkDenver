import { beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Route tests for the RSVP endpoint. Validation, session handling, and HTTP
 * contracts stay here; storage semantics (transaction, legacy normalization)
 * are covered in tests/unit/repo-events.test.ts.
 */

const mocks = vi.hoisted(() => ({
  requireMemberOrAdmin: vi.fn(),
  setEventRsvp: vi.fn(),
}));

vi.mock('../../lib/authz', () => ({
  requireMemberOrAdmin: mocks.requireMemberOrAdmin,
}));
vi.mock('../../lib/repo/events', () => ({
  setEventRsvp: mocks.setEventRsvp,
}));

import { POST } from '../../app/api/events/[id]/rsvp/route';

describe('POST /api/events/[id]/rsvp', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.requireMemberOrAdmin.mockResolvedValue({ role: 'member', claims: { sub: 'member' } });
    mocks.setEventRsvp.mockResolvedValue(true);
  });

  it('records a valid RSVP for the session role', async () => {
    const response = await POST(
      new Request('http://localhost/api/events/event-1/rsvp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'attending' }),
      }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );

    expect(response.status).toBe(200);
    expect(mocks.setEventRsvp).toHaveBeenCalledWith('event-1', 'member', 'attending');
  });

  it('rejects unsupported statuses without touching storage', async () => {
    const response = await POST(
      new Request('http://localhost/api/events/event-1/rsvp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'maybe' }),
      }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );

    expect(response.status).toBe(400);
    expect(mocks.setEventRsvp).not.toHaveBeenCalled();
  });

  it('answers 404 when the event no longer exists', async () => {
    mocks.setEventRsvp.mockResolvedValue(false);
    const response = await POST(
      new Request('http://localhost/api/events/missing/rsvp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'attending' }),
      }),
      { params: Promise.resolve({ id: 'missing' }) },
    );

    expect(response.status).toBe(404);
  });

  it('rejects unauthenticated requests', async () => {
    mocks.requireMemberOrAdmin.mockResolvedValue(null);
    const response = await POST(
      new Request('http://localhost/api/events/event-1/rsvp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'attending' }),
      }),
      { params: Promise.resolve({ id: 'event-1' }) },
    );

    expect(response.status).toBe(401);
    expect(mocks.setEventRsvp).not.toHaveBeenCalled();
  });
});
