/**
 * Data-access layer for events (Migration Plan Phase 3).
 *
 * This module is the ONLY place that should know how events are stored. Routes
 * call these functions instead of touching the database client directly, so
 * the storage engine can be swapped (Firestore -> Postgres, see
 * docs/migration-plan.md) without changing route logic or HTTP contracts.
 *
 * Semantics mirror the current Firestore implementation exactly:
 *   * Events are listed oldest-first by their `date` string; the role-based
 *     `archived` filter stays in the route because it depends on the session.
 *   * RSVP upserts are transactional: they read the current RSVP map
 *     (normalizing legacy array shapes) and fail when the event no longer
 *     exists. RSVPs are keyed by shared role, not individual identity.
 *   * Server timestamps are assigned inside this module.
 */

import { FieldValue, type QueryDocumentSnapshot } from 'firebase-admin/firestore';
import { getAdminDb } from '../firebase-admin';
import { normalizeEventRsvps, type EventRole, type RsvpStatus } from '../event-rsvps';

export type EventDoc = Record<string, unknown> & { id: string };

export type CreateEventInput = {
  title: string;
  date: string;
  time: string;
  location: string;
  description: string;
};

/** Returns events ordered by date ascending (the calendar's ordering). */
export async function listEvents(limit: number): Promise<EventDoc[]> {
  const snap = await getAdminDb()
    .collection('events')
    .orderBy('date', 'asc')
    .limit(limit)
    .get();
  return snap.docs.map(
    (doc: QueryDocumentSnapshot) => ({ id: doc.id, ...doc.data() }) as EventDoc,
  );
}

/** Creates a new, unarchived event with an empty RSVP map and returns its ID. */
export async function createEvent(input: CreateEventInput): Promise<{ id: string }> {
  const ref = getAdminDb().collection('events').doc();
  await ref.set({
    title: input.title,
    date: input.date,
    time: input.time,
    location: input.location,
    description: input.description,
    archived: false,
    rsvps: [],
    createdAt: FieldValue.serverTimestamp(),
  });
  return { id: ref.id };
}

export async function deleteEvent(id: string): Promise<void> {
  await getAdminDb().collection('events').doc(id).delete();
}

export async function updateEvent(id: string, updates: Record<string, unknown>): Promise<void> {
  await getAdminDb().collection('events').doc(id).update(updates);
}

/**
 * Transactionally records a role-keyed RSVP. Returns false when the event no
 * longer exists so the route can answer 404. Legacy array-shaped RSVP values
 * are normalized before the new role entry is merged in.
 */
export async function setEventRsvp(
  id: string,
  role: EventRole,
  status: RsvpStatus,
): Promise<boolean> {
  const db = getAdminDb();
  const eventRef = db.collection('events').doc(id);

  return db.runTransaction(async (transaction) => {
    const event = await transaction.get(eventRef);
    if (!event.exists) return false;

    const rsvps = normalizeEventRsvps(event.get('rsvps'));
    transaction.update(eventRef, {
      rsvps: {
        ...rsvps,
        [role]: {
          status,
          updatedAt: FieldValue.serverTimestamp(),
        },
      },
    });
    return true;
  });
}
