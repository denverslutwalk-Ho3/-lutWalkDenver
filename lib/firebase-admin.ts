/**
 * Server-side Firebase Admin SDK client.
 * Used in Next.js API routes (Node.js runtime only — not Edge runtime).
 *
 * The app is initialised lazily and only once, which is safe under Next.js
 * hot-reload because the module cache persists across reloads in development.
 */

import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';

function getFirebaseAdminApp() {
  if (getApps().length > 0) {
    // Already initialised — return the existing app
    return getApps()[0]!;
  }

  const projectId = process.env.FIREBASE_PROJECT_ID;
  const clientEmail = process.env.FIREBASE_CLIENT_EMAIL;
  const rawPrivateKey = process.env.FIREBASE_PRIVATE_KEY;
  const privateKey = rawPrivateKey?.replace(/\\n/g, '\n');

  // Name every missing variable explicitly so the runtime log pinpoints the
  // fix in one read (Vercel Functions logs are the only diagnostics surface).
  if (!projectId || !clientEmail || !privateKey) {
    const missing = [
      !projectId && 'FIREBASE_PROJECT_ID',
      !clientEmail && 'FIREBASE_CLIENT_EMAIL',
      !privateKey && 'FIREBASE_PRIVATE_KEY',
    ].filter((name): name is string => typeof name === 'string');
    throw new Error(
      `Firebase Admin SDK is not configured. Missing or empty: ${missing.join(', ')}. ` +
        'Set the variable(s) in your hosting environment, then redeploy.',
    );
  }

  // Catch the most common paste error (key pasted without the literal \n
  // sequences, or with surrounding quotes) before the SDK does, so the log
  // names the fix instead of an opaque DECODER routines failure.
  if (!privateKey.startsWith('-----BEGIN PRIVATE KEY-----')) {
    throw new Error(
      'FIREBASE_PRIVATE_KEY is malformed: it must start with "-----BEGIN PRIVATE KEY-----". ' +
        'Re-paste the private key from the service-account JSON as one line, keeping the literal \\n sequences.',
    );
  }

  return initializeApp({
    credential: cert({ projectId, clientEmail, privateKey }),
    storageBucket: process.env.NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET,
  });
}

export function getAdminDb() {
  getFirebaseAdminApp();
  return getFirestore();
}

export function getAdminStorage() {
  getFirebaseAdminApp();
  return getStorage();
}
