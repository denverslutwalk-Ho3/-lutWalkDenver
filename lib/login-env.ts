/**
 * Configuration-presence checks for login diagnostics.
 *
 * These answer ONLY whether the variables that the fail-closed login rate
 * limiter depends on are present and non-empty — never their values. They are
 * surfaced through GET /api/auth/session so a sign-in outage can be diagnosed
 * from outside the deployment dashboard: the endpoint's own 503 already tells
 * the world that the limiter is unavailable, so naming which dependency is
 * missing discloses no meaningful additional attack surface.
 */

const FIREBASE_ADMIN_ENV_VARS = [
  'FIREBASE_PROJECT_ID',
  'FIREBASE_CLIENT_EMAIL',
  'FIREBASE_PRIVATE_KEY',
] as const;

function isEnvSet(name: string): boolean {
  const value = process.env[name];
  return typeof value === 'string' && value.trim().length > 0;
}

export function isAuthSecretConfigured(): boolean {
  return isEnvSet('AUTH_SECRET');
}

export function isFirebaseAdminEnvConfigured(): boolean {
  return FIREBASE_ADMIN_ENV_VARS.every((name) => isEnvSet(name));
}

export function getMissingFirebaseAdminEnvVars(): string[] {
  return FIREBASE_ADMIN_ENV_VARS.filter((name) => !isEnvSet(name));
}

export function describeLoginDependencyError(error: unknown): string {
  if (error instanceof Error) {
    if (/Firebase Admin SDK is not configured/i.test(error.message)) {
      return 'firebase_admin_not_configured';
    }
    if (/FIREBASE_PRIVATE_KEY is malformed/i.test(error.message)) {
      return 'firebase_private_key_malformed';
    }
    if (/AUTH_SECRET is not configured/i.test(error.message)) {
      return 'auth_secret_not_configured';
    }
    if (/Unable to determine client address/i.test(error.message)) {
      return 'client_address_unavailable';
    }
  }

  if (typeof error === 'object' && error !== null && 'code' in error) {
    const code = (error as { code?: unknown }).code;
    if (typeof code === 'number') {
      if (code === 5) return 'firestore_not_found';
      if (code === 7) return 'firestore_permission_denied';
      if (code === 14) return 'firestore_unavailable';
    }
  }

  if (typeof error === 'object' && error !== null && 'code' in error) {
    const code = (error as { code?: unknown }).code;
    if (typeof code === 'string') {
      return `firebase_error_${code.toLowerCase().replace(/[^a-z0-9]+/g, '_')}`;
    }
  }

  return 'login_dependency_unknown';
}
