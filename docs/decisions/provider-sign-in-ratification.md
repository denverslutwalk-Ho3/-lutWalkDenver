# Decision brief: ratify or remove the provider sign-in bridge

**Status:** Open — awaiting a community decision.
**Scope:** Email/password, Google, and phone sign-in via the optional Supabase Auth bridge introduced in PR #30.

## Background

- PR #19 added Firebase provider sign-in (email/Google/phone).
- PR #29 removed it: provider auth required sharing member data with US-hosted infrastructure, conflicting with the project's privacy commitments. The shared-password core was untouched.
- PR #30 added an optional Supabase Auth bridge (EU-hosted) mirroring #19's design: browser sign-in → server-side token verification → the same `sw_auth` member cookie. Provider sign-ins can only ever receive the **member** role; admin access stays behind the shared admin password.
- The bridge is **inert today**: `SupabaseSignIn` renders nothing unless `NEXT_PUBLIC_SUPABASE_URL` and `NEXT_PUBLIC_SUPABASE_ANON_KEY` are configured.
- Current state: the bridge UI offers sign-in only — public signup was removed, so provider accounts must be provisioned by an organizer in the Supabase dashboard. The route also honors the member access lock: an unset `MEMBER_PASSWORD` disables provider sign-in with the same 503 as the password route.
- Provider sign-in remains fail-closed until `SUPABASE_MEMBER_SIGNIN_ENABLED=true` and `NEXT_PUBLIC_SUPABASE_MEMBER_SIGNIN_ENABLED=true` are configured. The server route additionally requires `app_metadata.memberApproved === true`; organizers must set this trusted app metadata when provisioning a member. It is not enough to create a Supabase account or expose `user_metadata`.

## The tension

The README defers individual member accounts (step 8) "until the community requires individual identity and permissions." Provider sign-in *is* individual identity, reintroduced through a values-aligned provider. This brief exists so the community decides deliberately rather than by drift.

## Options

1. **Keep the bridge, do not enable it (current default).** No action; the code stays dormant until a future decision enables it.
2. **Enable the bridge.** Requires Phase 0 of the migration plan: a Supabase EU project, the four `SUPABASE*` environment variables in Vercel, provider enablement in the Supabase dashboard, the production domain added to the Auth redirect allow-list, and a Twilio/MessageBird account if phone sign-in is wanted.
3. **Remove the bridge entirely.** Simplest privacy posture: deletes PR #30's code and reverts to shared-password-only access.

## Security impact

- The shared-password core (`MEMBER_PASSWORD` / `ADMIN_PASSWORD`, `sw_auth` / `sw_admin` cookies) in every option.
- The role boundary: provider sign-ins never grant the admin role.
- Login rate limiting and its fail-closed behavior.

## Decision inputs for the community

- With the bridge enabled, Supabase (EU) processes member authentication data; the shared-password flow means no third party touches sign-in at all.
- Phone sign-in requires a third-party SMS vendor and exposes member phone numbers to that vendor.
- Enabling the bridge moves part of the trust boundary from "our server only" to "our server plus Supabase EU"; that trade should be an explicit, minuted community choice either way.
