'use client';

import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';

import {
  getSupabaseBrowserClient,
  isSupabaseBrowserConfigured,
} from '../../lib/supabase';

type SupabaseSignInProps = {
  onSuccess: () => void;
};

type SignInError = { code?: string; status?: number; message?: string } | null | unknown;

function errorMessage(error: SignInError) {
  const code = (error as { code?: string } | null)?.code ?? '';
  const status = (error as { status?: number } | null)?.status;

  switch (code) {
    case 'invalid_credentials':
      return 'That email or password was not accepted. Check your details and try again.';
    case 'user_already_exists':
      return 'That email already has an account. Use Sign in instead.';
    case 'email_not_confirmed':
      return 'Check your email for a confirmation link, then sign in.';
    case 'weak_password':
      return 'Please choose a stronger password.';
    case 'otp_expired':
    case 'otp_disabled':
      return 'That code was not accepted or has expired. Request a new one.';
    case 'over_request_rate_limit':
    case 'over_email_send_rate_limit':
      return 'Too many attempts. Please wait before trying again.';
    case 'user_banned':
      return 'This account cannot sign in. Contact an organizer.';
    default:
      if (status === 422) {
        return 'That phone number or code was not accepted. Check it and try again.';
      }
      return 'Sign-in failed. Please try again later.';
  }
}

export default function SupabaseSignIn({ onSuccess }: SupabaseSignInProps) {
  const configured = isSupabaseBrowserConfigured();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [phone, setPhone] = useState('');
  const [code, setCode] = useState('');
  const [codeSent, setCodeSent] = useState(false);
  const [message, setMessage] = useState('');
  const [isError, setIsError] = useState(false);
  const [pending, setPending] = useState(false);
  // Tracks whether the mount-time OAuth-return check already ran.
  const oauthChecked = useRef(false);

  const completeSignIn = async (idToken: string) => {
    const response = await fetch('/api/auth/supabase', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'include',
      body: JSON.stringify({ idToken }),
    });

    if (!response.ok) {
      const data = await response.json().catch(() => null) as { message?: string } | null;
      setIsError(true);
      setMessage(data?.message ?? 'Sign-in failed. Please try again later.');
      return;
    }

    onSuccess();
  };

  useEffect(() => {
    // Google sign-in returns to this page as a full redirect. Finish the
    // bridge with the session Supabase stored during the redirect.
    if (!configured || oauthChecked.current) return;
    oauthChecked.current = true;

    const client = getSupabaseBrowserClient();
    client.auth.getSession()
      .then(({ data }) => {
        const token = data.session?.access_token;
        if (token) {
          setMessage('Finishing sign-in\u2026');
          void completeSignIn(token).then(() => {
            void client.auth.signOut();
          });
        }
      })
      .catch(() => {
        // No pending OAuth session; nothing to do.
      });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [configured]);

  if (!configured) {
    return null;
  }

  const run = async (action: () => Promise<{ data: { session?: { access_token?: string } | null }; error?: SignInError }>) => {
    setPending(true);
    setIsError(false);
    setMessage('');

    try {
      const { data, error } = await action();
      if (error) {
        throw error;
      }
      const token = data.session?.access_token;
      if (!token) {
        setIsError(false);
        setMessage('Check your email for a confirmation link, then sign in.');
        return;
      }
      await completeSignIn(token);
    } catch (err) {
      setIsError(true);
      setMessage(errorMessage(err));
    } finally {
      setPending(false);
    }
  };

  const handleEmailSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const client = getSupabaseBrowserClient();

    void run(() => client.auth.signInWithPassword({ email, password }));
  };

  const handleCreateAccount = () => {
    const client = getSupabaseBrowserClient();

    void run(() => client.auth.signUp({ email, password }));
  };

  const handleGoogle = () => {
    const client = getSupabaseBrowserClient();

    // Redirect flow: the browser returns to this page and the effect above
    // completes the bridge. Supabase has no popup API like the old Firebase
    // Google sign-in.
    void client.auth.signInWithOAuth({
      provider: 'google',
      options: { redirectTo: window.location.origin + '/login' },
    }).catch((err: SignInError) => {
      setIsError(true);
      setMessage(errorMessage(err));
    });
  };

  const handleSendCode = () => {
    const client = getSupabaseBrowserClient();

    setPending(true);
    setIsError(false);
    setMessage('');

    client.auth.signInWithOtp({ phone })
      .then(() => {
        setCodeSent(true);
        setMessage('A verification code was sent. Enter it below to finish signing in.');
      })
      .catch((err: SignInError) => {
        setIsError(true);
        setMessage(errorMessage(err));
      })
      .finally(() => setPending(false));
  };

  const handleVerify = () => {
    const client = getSupabaseBrowserClient();

    setPending(true);
    setIsError(false);
    setMessage('');

    void run(() => client.auth.verifyOtp({ phone, token: code, type: 'sms' }));
  };

  return (
    <div className="gate-form">
      <p className="helper">
        Community members can also sign in with an email address, a Google account, or a
        phone number. Provider sign-ins receive member access only.
      </p>

      <form onSubmit={handleEmailSubmit}>
        <label htmlFor="supabase-email">Email</label>
        <div className="form-row">
          <input
            id="supabase-email"
            name="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
          />
        </div>
        <label htmlFor="supabase-password">Password</label>
        <div className="form-row">
          <input
            id="supabase-password"
            name="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
        </div>
        <div className="btn-row btn-row--start">
          <button className="btn" type="submit" disabled={pending} aria-busy={pending}>
            {pending ? 'Checking\u2026' : 'Sign in'}
          </button>
          <button className="btn btn-secondary" type="button" disabled={pending} onClick={handleCreateAccount}>
            Create account
          </button>
        </div>
      </form>

      <div className="btn-row btn-row--start">
        <button className="btn btn-secondary" type="button" disabled={pending} onClick={handleGoogle}>
          Sign in with Google
        </button>
      </div>

      <div className="form-row">
        <label htmlFor="supabase-phone" className="sr-only">Phone number including country code</label>
        <input
          id="supabase-phone"
          name="phone"
          type="tel"
          placeholder="+1 303 555 0100"
          value={phone}
          onChange={(event) => setPhone(event.target.value)}
        />
        <button
          className="btn btn-secondary"
          type="button"
          disabled={pending || phone.trim() === ''}
          onClick={handleSendCode}
        >
          Send code
        </button>
      </div>
      {codeSent ? (
        <div className="form-row">
          <label htmlFor="supabase-code" className="sr-only">Verification code</label>
          <input
            id="supabase-code"
            name="code"
            inputMode="numeric"
            placeholder="Verification code"
            value={code}
            onChange={(event) => setCode(event.target.value)}
          />
          <button
            className="btn"
            type="button"
            disabled={pending || code.trim() === ''}
            onClick={handleVerify}
          >
            Verify
          </button>
        </div>
      ) : null}

      <p
        className={isError ? 'form-message form-message--error' : 'form-message'}
        role={isError ? 'alert' : 'status'}
        aria-live="polite"
      >
        {message}
      </p>
    </div>
  );
}
