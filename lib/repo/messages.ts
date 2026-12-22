/**
 * Data-access layer for encrypted member chat messages (Phase 1).
 *
 * Chat text is ciphertext when `encrypted` is true; this module never needs to
 * understand the content. Sender labels are role-derived ('Member'/'Organizer')
 * upstream — no member identity is stored or returned here.
 */

import { FieldValue, type QueryDocumentSnapshot } from 'firebase-admin/firestore';
import { getAdminDb } from '../firebase-admin';

export type MessageDoc = {
  id: string;
  sender: string;
  text: string;
  encrypted: boolean;
  createdAt: unknown;
};

export type CreateMessageInput = {
  sender: string;
  text: string;
  encrypted: boolean;
};

/**
 * Newest `limit` messages, returned oldest-first for display (mirrors the
 * current route behavior: Firestore desc query, reversed in memory).
 */
export async function listRecentMessages(limit: number): Promise<MessageDoc[]> {
  const snap = await getAdminDb()
    .collection('messages')
    .orderBy('createdAt', 'desc')
    .limit(limit)
    .get();
  return [...snap.docs]
    .reverse()
    .map((doc: QueryDocumentSnapshot) => {
      const data = doc.data();
      return {
        id: doc.id,
        sender: typeof data.sender === 'string' ? data.sender : 'Member',
        text: typeof data.text === 'string' ? data.text : '',
        encrypted: data.encrypted === true,
        createdAt: data.createdAt,
      };
    });
}

export async function createMessage(input: CreateMessageInput): Promise<{ id: string }> {
  const ref = await getAdminDb().collection('messages').add({
    sender: input.sender,
    text: input.text,
    encrypted: input.encrypted,
    createdAt: FieldValue.serverTimestamp(),
  });
  return { id: ref.id };
}
