import { afterEach, describe, expect, it } from 'vitest';

import {
  describeLoginDependencyError,
  getMissingFirebaseAdminEnvVars,
  isAuthSecretConfigured,
  isFirebaseAdminEnvConfigured,
} from '../../lib/login-env';

const ORIGINAL_ENV = { ...process.env };

afterEach(() => {
  process.env.AUTH_SECRET = ORIGINAL_ENV.AUTH_SECRET;
  process.env.FIREBASE_PROJECT_ID = ORIGINAL_ENV.FIREBASE_PROJECT_ID;
  process.env.FIREBASE_CLIENT_EMAIL = ORIGINAL_ENV.FIREBASE_CLIENT_EMAIL;
  process.env.FIREBASE_PRIVATE_KEY = ORIGINAL_ENV.FIREBASE_PRIVATE_KEY;
});

describe('login env presence checks', () => {
  it('reports AUTH_SECRET present when set', () => {
    process.env.AUTH_SECRET = 'some-secret';
    expect(isAuthSecretConfigured()).toBe(true);
  });

  it('treats AUTH_SECRET as absent when empty or whitespace', () => {
    process.env.AUTH_SECRET = '';
    expect(isAuthSecretConfigured()).toBe(false);
    process.env.AUTH_SECRET = '   ';
    expect(isAuthSecretConfigured()).toBe(false);
    delete process.env.AUTH_SECRET;
    expect(isAuthSecretConfigured()).toBe(false);
  });

  it('reports Firebase env configured when all three variables are set', () => {
    process.env.FIREBASE_PROJECT_ID = 'project';
    process.env.FIREBASE_CLIENT_EMAIL = 'svc@example.iam.gserviceaccount.com';
    process.env.FIREBASE_PRIVATE_KEY = '-----BEGIN PRIVATE KEY-----\\nkey';
    expect(isFirebaseAdminEnvConfigured()).toBe(true);
  });

  it('treats any missing or empty Firebase variable as not configured', () => {
    process.env.FIREBASE_PROJECT_ID = 'project';
    process.env.FIREBASE_CLIENT_EMAIL = 'svc@example.iam.gserviceaccount.com';
    process.env.FIREBASE_PRIVATE_KEY = '-----BEGIN PRIVATE KEY-----\\nkey';
    expect(isFirebaseAdminEnvConfigured()).toBe(true);

    delete process.env.FIREBASE_PRIVATE_KEY;
    expect(isFirebaseAdminEnvConfigured()).toBe(false);

    process.env.FIREBASE_PRIVATE_KEY = '   ';
    expect(isFirebaseAdminEnvConfigured()).toBe(false);

    process.env.FIREBASE_PRIVATE_KEY = '-----BEGIN PRIVATE KEY-----\\nkey';
    delete process.env.FIREBASE_PROJECT_ID;
    expect(isFirebaseAdminEnvConfigured()).toBe(false);
  });

  it('names only missing Firebase Admin variables', () => {
    process.env.FIREBASE_PROJECT_ID = 'project';
    delete process.env.FIREBASE_CLIENT_EMAIL;
    delete process.env.FIREBASE_PRIVATE_KEY;

    expect(getMissingFirebaseAdminEnvVars()).toEqual([
      'FIREBASE_CLIENT_EMAIL',
      'FIREBASE_PRIVATE_KEY',
    ]);
  });

  it('redacts login dependency exceptions to stable categories', () => {
    expect(describeLoginDependencyError(
      new Error('FIREBASE_PRIVATE_KEY is malformed: secret=do-not-print'),
    )).toBe('firebase_private_key_malformed');
    expect(describeLoginDependencyError(
      new Error('Firebase Admin SDK is not configured. Missing or empty: FIREBASE_PROJECT_ID'),
    )).toBe('firebase_admin_not_configured');
    expect(describeLoginDependencyError({ code: 7 })).toBe('firestore_permission_denied');
    expect(describeLoginDependencyError(
      new Error('Unable to determine client address for login rate limiting'),
    )).toBe('client_address_unavailable');
    expect(describeLoginDependencyError({ code: 'UNAVAILABLE' })).toBe(
      'firebase_error_unavailable',
    );
    expect(describeLoginDependencyError(new Error('secret=do-not-print'))).toBe(
      'login_dependency_unknown',
    );
  });
});
