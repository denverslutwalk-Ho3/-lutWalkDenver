import { NextResponse } from 'next/server';
import { requireMemberOrAdmin } from '../../../../../lib/authz';
import { RSVP_STATUSES, type RsvpStatus } from '../../../../../lib/event-rsvps';
import { setEventRsvp } from '../../../../../lib/repo/events';

export async function POST(
  request: Request,
  { params }: { params: Promise<{ id: string }> },
) {
  const session = await requireMemberOrAdmin();
  if (!session) {
    return NextResponse.json({ error: 'Unauthorized' }, { status: 401 });
  }
  const { id } = await params;
  try {
    const body: unknown = await request.json();
    const status = body && typeof body === 'object' && !Array.isArray(body)
      ? (body as { status?: unknown }).status
      : undefined;
    if (typeof status !== 'string' || !RSVP_STATUSES.includes(status as RsvpStatus)) {
      return NextResponse.json({ error: 'Invalid RSVP status' }, { status: 400 });
    }

    const updated = await setEventRsvp(id, session.role, status as RsvpStatus);
    if (!updated) return NextResponse.json({ error: 'Event not found' }, { status: 404 });
    return NextResponse.json({ ok: true });
  } catch (err) {
    console.error('POST /api/events/[id]/rsvp error:', err);
    return NextResponse.json({ error: 'Failed to RSVP' }, { status: 500 });
  }
}
