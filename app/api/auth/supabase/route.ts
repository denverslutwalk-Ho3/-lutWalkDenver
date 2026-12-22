import { NextResponse } from 'next/server';

import { signToken } from '../../../../lib/auth';
import { isMemberLoginConfigured } from '../../../../lib/passwords';
import { getSupabaseAdminClient } from '../../../../lib/supabase-admin';
import { clearLoginAttempts, consumeLoginAttempt } from '../../../../lib/login-rate-limit';
import { memberPasswordVersion } from '../../../../lib/session-version';
import {
  describeLoginDependencyError,
  getMissingFirebaseAdminEnvVars,
  isAuthSecretConfigured,
  isFirebaseAdminEnvConfigured,
} from '../../../../lib/login-env';

// Same-origin API route. Verifies a Supabase Auth access token (JWT) issued by
// one of the configured sign-in methods and mints the same signed member
// session cookie used by the shared-password login. Supabase sign-ins only
// ever receive the member role; administrator access stays on /admin-login.
// Provider sign-in respects the same member access lock as the password
// route: an unset MEMBER_PASSWORD disables member access through every path.
export async function POST(request: Request) {
  if (process.env.SUPABASE_MEMBER_SIGNIN_ENABLED !== 'true') {
    return NextResponse.json(
      { ok: false, message: 'Member sign-in is not enabled. Contact an organizer.' },
      { status: 503 },
    );
  }

  if (!isMemberLoginConfigured()) {
    return NextResponse.json(
      { ok: false, message: 'Member access is not configured yet. Contact an organizer.' },
      { status: 503 },
    );
  }

  let body: { idToken?: unknown };
  try {
    body = await request.json() as { idToken?: unknown };
  } catch {
    return NextResponse.json({ ok: false }, { status: 400 });
  }

  const idToken = typeof body.idToken === 'string' ? body.idToken : '';
  if (!idToken) {
    return NextResponse.json({ ok: false }, { status: 400 });
  }

  if (!isAuthSecretConfigured()) {
    console.error('Supabase sign-in preflight unavailable: auth_secret_not_configured');
    return NextResponse.json(
      { ok: false, message: 'Sign-in is temporarily unavailable. Please try again later.' },
      { status: 503 },
    );
  }

  if (!isFirebaseAdminEnvConfigured()) {
    console.error(
      `Supabase sign-in preflight unavailable: missing_firebase_admin_env=${getMissingFirebaseAdminEnvVars().join(',')}`,
    );
    return NextResponse.json(
      { ok: false, message: 'Sign-in is temporarily unavailable. Please try again later.' },
      { status: 503 },
    );
  }

  let rateLimit: Awaited<ReturnType<typeof consumeLoginAttempt>>;
  try {
    rateLimit = await consumeLoginAttempt(request, 'member');
  } catch (err) {
    console.error(
      `Supabase sign-in rate limit unavailable: ${describeLoginDependencyError(err)}`,
    );
    return NextResponse.json(
      { ok: false, message: 'Sign-in is temporarily unavailable. Please try again later.' },
      { status: 503 },
    );
  }

  if (!rateLimit.allowed) {
    return NextResponse.json(
      { ok: false, message: 'Too many sign-in attempts. Please wait before trying again.' },
      { status: 429, headers: { 'Retry-After': String(rateLimit.retryAfterSeconds) } },
    );
  }

  // Server-side verification against the Supabase Auth service (service-role
  // client): signature, expiry, and audience are checked by Supabase itself,
  // mirroring the Firebase Admin verifyIdToken step of the original bridge.
  let user;
  try {
    const { data, error } = await getSupabaseAdminClient().auth.getUser(idToken);
    if (error) {
      throw error;
    }
    user = data.user;
  } catch (err) {
    console.error('Supabase access token verification failed:', err);
    return NextResponse.json(
      { ok: false, message: 'That sign-in was not valid or has expired. Please try again.' },
      { status: 401 },
    );
  }

  if (!user?.id) {
    return NextResponse.json(
      { ok: false, message: 'That sign-in was not valid or has expired. Please try again.' },
      { status: 401 },
    );
  }

  if (user.app_metadata?.memberApproved !== true) {
    return NextResponse.json(
      { ok: false, message: 'That account is not approved for member access.' },
      { status: 403 },
    );
  }

  try {
    await clearLoginAttempts(request, 'member');
  } catch (err) {
    console.error('Unable to clear member login rate limit:', err);
    return NextResponse.json(
      { ok: false, message: 'Sign-in is temporarily unavailable. Please try again later.' },
      { status: 503 },
    );
  }

  const token = signToken({ sub: 'member', pv: memberPasswordVersion() });
  const response = NextResponse.json({ ok: true });

  response.cookies.set({
    name: 'sw_auth',
    value: token,
    httpOnly: true,
    path: '/',
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    maxAge: 60 * 60 * 24 * 30,
  });

  // Keep admin/member sessions isolated: member login clears any admin session.
  response.cookies.set({
    name: 'sw_admin',
    value: '',
    httpOnly: true,
    path: '/',
    maxAge: 0,
  });

  return response;
}
