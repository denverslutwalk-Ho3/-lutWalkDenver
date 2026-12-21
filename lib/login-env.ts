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
