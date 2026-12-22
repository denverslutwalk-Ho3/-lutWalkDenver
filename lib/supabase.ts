'use client';

/**
 * Browser-side Supabase client for the optional provider sign-in bridge.
 *
 * The URL and anon key are public identifiers (like the old Firebase web
 * config); they only allow a browser to start a sign-in flow. Token
 * verification and session issuance happen server-side in
 * /api/auth/supabase. If the public variables are unset the component-level
 * helper reports "not configured" instead of throwing.
 */

import { createClient, type SupabaseClient } from '@supabase/supabase-js';

let cachedClient: SupabaseClient | null = null;

export function isSupabaseBrowserConfigured(): boolean {
  return Boolean(
    process.env.NEXT_PUBLIC_SUPABASE_URL &&
    process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY &&
    process.env.NEXT_PUBLIC_SUPABASE_MEMBER_SIGNIN_ENABLED === 'true',
  );
}

export function getSupabaseBrowserClient(): SupabaseClient {
  if (!isSupabaseBrowserConfigured()) {
    throw new Error(
      'Supabase sign-in is not configured. ' +
        'Set NEXT_PUBLIC_SUPABASE_URL and NEXT_PUBLIC_SUPABASE_ANON_KEY.',
    );
  }

  if (cachedClient) {
    return cachedClient;
  }

  cachedClient = createClient(
    process.env.NEXT_PUBLIC_SUPABASE_URL!,
    process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!,
    {
      auth: {
        persistSession: false,
        detectSessionInUrl: false,
      },
    },
  );

  return cachedClient;
}
