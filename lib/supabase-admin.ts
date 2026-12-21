/**
 * Server-side Supabase client for auth-token verification.
 *
 * Used only in Node.js API routes. The service-role key bypasses Supabase
 * authorization (Row Level Security), so it must never reach the browser,
 * logs, or client bundles — same discipline as the Firebase private key.
 *
 * Initialised lazily and only once; throws a clear error when unconfigured so
 * the bridge route can answer 503 instead of silently failing open.
 */

import { createClient, type SupabaseClient } from '@supabase/supabase-js';

let cachedClient: SupabaseClient | null = null;

export function getSupabaseAdminClient(): SupabaseClient {
  if (cachedClient) {
    return cachedClient;
  }

  const url = process.env.SUPABASE_URL;
  const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;

  if (!url || !serviceRoleKey) {
    throw new Error(
      'Supabase admin client is not configured. ' +
        'Set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY in your environment.',
    );
  }

  cachedClient = createClient(url, serviceRoleKey, {
    auth: {
      // Tokens are verified per-request; no session persistence server-side.
      persistSession: false,
      autoRefreshToken: false,
    },
  });

  return cachedClient;
}
