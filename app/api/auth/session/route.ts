import { NextResponse } from 'next/server';
import { getServerSession } from '../../../../lib/authz';
import { isAdminLoginConfigured, isMemberLoginConfigured } from '../../../../lib/passwords';
import {
  isAuthSecretConfigured,
  isFirebaseAdminEnvConfigured,
} from '../../../../lib/login-env';

export async function GET() {
  const session = await getServerSession();
  return NextResponse.json({
    role: session?.role ?? null,
    memberLoginConfigured: isMemberLoginConfigured(),
    adminLoginConfigured: isAdminLoginConfigured(),
    // Configuration-presence flags for diagnosing the fail-closed rate
    // limiter from outside (values are never exposed, only set/unset).
    authSecretConfigured: isAuthSecretConfigured(),
    firebaseAdminEnvConfigured: isFirebaseAdminEnvConfigured(),
  });
}
