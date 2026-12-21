# Migration Plan: Firebase → Postgres + S3-compatible storage

> **Status: IN PROGRESS — migration tooling and repo abstractions exist; no production cutover has occurred.**
> This document is the plan of record. Work happens in the phase order below,
> one mergeable PR per phase, with the site functional between phases.
>
> Owner decisions recorded so far (2026-12):
> - Firebase will be removed from the stack. Mistral remains the AI provider for
>   `/ai-chat` (the trauma-informed peer-support assistant).
> - Target under owner review: **Supabase, EU region (Frankfurt)** — one open-source vendor
>   replacing database, storage, and sign-in bridge. Region and DPA require owner verification.
> - Data: **full migration** of all live community content. Nothing is dropped.
> - Sequencing: **after the Vercel go-live is complete** (DNS + CSP PR + provider
>   verification). One change stream at a time.

## 1. What stays, what changes

### Unchanged (frameworks, design, and behavior)

- Next.js 15.5 (App Router), React 19, TypeScript, custom CSS — no rebuild.
- All pages, components, and visual design.
- The cookie session model: `sw_auth` (30d) / `sw_admin` (8h), HMAC-signed JWTs
  (`lib/auth.ts`, `lib/auth-edge.ts`), password-versioning, mutually exclusive roles.
- The shared-password verification itself uses deployment environment values, but login rate limiting currently depends on Firestore; both must be migrated or replaced together.
- Middleware, all API route contracts, rate-limiting behavior (fail-closed, 429/503).
- Mistral for `/ai-chat` (`MISTRAL_API_KEY`, server-only).

### Replaced

| Job | Today | Target |
|---|---|---|
| Database | Firestore (Admin SDK) | Postgres (Supabase EU) |
| File storage | Firebase Storage | Supabase Storage (S3-compatible) |
| Optional member sign-in bridge | Firebase Auth → `sw_auth` cookie | Removed on Firebase (PR #29), then re-added on **Supabase Auth** (owner decision): same `sw_auth` cookie, same bridge design as PR #19 |

### Non-negotiables carried into the new stack

- Server-side-only data access. No database credentials in the browser, ever.
- Authenticated media routes; per-post upload path scoping preserved exactly.
- Login rate limiting stays fail-closed with non-reversible (HMACed) address keys.
- No auto-published scraped/automated content; human review required.
- No secrets in git, logs, or client bundles.

## 2. Current Firebase touchpoints (verified against `main`)

| Touchpoint | Files | Migration note |
|---|---|---|
| Firestore reads/writes | 13+ API routes (posts, replies, messages, events, RSVPs, products, gallery, ai-agents, ai-chat, reports/audit, community-agreement, storage cleanup) | All via `getAdminDb()`; swap the client, keep route logic |
| Storage | `upload`, `storage`, `archive-media` routes; gallery/post image paths | Preserve path-scoping logic verbatim |
| Auth bridge | `app/api/auth/firebase`, `app/components/FirebaseSignIn.tsx`, `lib/firebase.ts`, `getAdminAuth()` | **Removed in Phase 5** — deleted, not migrated |
| Rate limits | `internal_login_rate_limits` collection | Schema only; data is disposable |
| Tests | Route tests mock `@/lib/firebase-admin` | Update with each phase's PR |
| Env vars | `FIREBASE_PROJECT_ID`, `FIREBASE_CLIENT_EMAIL`, `FIREBASE_PRIVATE_KEY`, `NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET` | Retired last, never first |

## 3. Target schema (Firestore → Postgres)

Principles: Firestore auto-IDs become text primary keys (external links keep working);
timestamps become `timestamptz`; document arrays become JSONB or join tables per case.

```sql
-- Skeleton; finalize in the Phase 1 PR.
create table posts (
  id            text primary key,            -- preserved Firestore ID
  author_role   text not null,
  title         text not null,
  body          text not null,
  image_path    text,
  created_at    timestamptz not null,
  updated_at    timestamptz
);

create table post_replies (
  id            text primary key,
  post_id       text not null references posts (id) on delete cascade,
  author_role   text not null,
  body          text not null,
  created_at    timestamptz not null
);

create table messages (            -- encrypted member chat payloads
  id            text primary key,
  room          text not null,
  sender_ref    text not null,               -- role/session reference, not a name
  ciphertext    text not null,               -- browser-encrypted; format unchanged
  created_at    timestamptz not null
);

create table events (
  id            text primary key,
  title         text not null,
  description   text,
  starts_at     timestamptz not null,
  ends_at       timestamptz,
  location      text,
  created_at    timestamptz not null
);

create table event_rsvps (
  id            text primary key,
  event_id      text not null references events (id) on delete cascade,
  session_ref   text not null,               -- role/session reference, not a name
  created_at    timestamptz not null,
  unique (event_id, session_ref)
);

create table products      ( /* shop/zines */ );
create table gallery_assets( /* media registry */ );
create table ai_agents     ( /* admin-built assistants; prompts max 8000 chars */ );
create table reports       ( /* moderation reports */ );
create table audit_log     ( /* moderator actions; append-only */ );
create table community_agreement_acceptances (
  id            text primary key,
  session_ref   text not null,
  accepted_at   timestamptz not null
);

create table login_rate_limits (         -- replaces internal_login_rate_limits
  address_key   text not null,           -- HMACed, non-reversible (unchanged)
  role          text not null,
  attempts      integer not null default 0,
  window_start  timestamptz not null,
  expires_at    timestamptz not null,
  primary key (address_key, role)
);
create index on login_rate_limits (expires_at);   -- TTL-equivalent cleanup
```

## 4. Phases (each a separate mergeable PR)

| Phase | Deliverable | Est. effort |
|---|---|---|
| 0 | Owner: create Supabase project (EU/Frankfurt), record DPA, put service keys into Vercel env vars (never in git) | 1 h (owner) |
| 1 | This doc finalized + schema SQL + `lib/repo/*` data-access layer (thin wrappers; routes untouched, tests unchanged) — **in progress**: `schema.sql` shipped with Phase 2; repo layer started with `posts` (incl. replies) and `messages`, the pattern for the remaining domains | 8–12 h |
| 2 | `scripts/export-firestore.mjs` (→ NDJSON, records per-collection document counts and byte totals) and `scripts/import-postgres.mjs` (idempotent, `--dry-run` mode) — tooling written; input validation and serialization regressions covered; credential-backed run pending | 6–8 h |
| 3 | Route swaps by domain, one PR each: posts (done) → events (done — `lib/repo/events.ts` behind `events`, `events/[id]`, `events/[id]/rsvp`; date-asc ordering, role-keyed transactional RSVPs, and legacy-array normalization preserved) → messages → gallery → products → ai-agents → reports → community-agreement. Route logic unchanged; repo layer swapped; tests mocked to the repo boundary | 12–20 h |
| 4 | Storage repo abstraction merged: `lib/repo/storage.ts` is the storage-aware module and the listed routes call it. The single-bucket Firebase layout remains active until the Supabase cutover, where the public/private split becomes a repo-internal concern | 6–8 h |
| 5 | Auth code merged in two PRs. **PR #29** removed Firebase provider auth with the shared-password core untouched. PR #30 adds the Supabase Auth bridge: browser widget → `/api/auth/supabase` → service-role token verification → same fail-closed rate limit → same `sw_auth` cookie. Community ratification/enablement remains open; phone auth needs a Twilio/MessageBird account | 4–6 h |
| 6 | Cutover verification, then the removal PR: delete `lib/firebase-admin.ts`, Firebase deps from `package.json`, retire env vars, update README/runbook. Pending | 2–4 h |

Dry-run requires every mapped NDJSON file and rejects malformed input. Redacted `storageOwnerHash` markers are rejected until an approved secure restoration process exists; no production migration has been run.

**Total estimate: 40–60 hours across ~10–12 PRs (3–5 weeks part-time).** Stated
honestly per the project's verification protocol; this is not a weekend task.

### Repo-layer pattern (Phase 1)

`lib/repo/` is the only place that knows how data is stored. Rules:

* Routes call repo functions; they never touch the database client directly.
* Repo functions reproduce current Firestore semantics exactly — transactional
  reply counters, non-cascading reply deletion, `storageOwnerHash` never leaves
  the module toward a response, sender labels stay role-derived.
* Display formatting (timestamps, category normalization) stays in routes; the
  repo returns storage-shaped records.
* When a repo function for a domain exists and its tests pass, the Phase 3 swap
  for that domain can change the storage engine behind it without touching the
  route's HTTP contract.

## 5. Data-preservation checklist (full migration)

1. Pre-flight: record per-collection document counts and per-bucket file counts +
   byte sizes in this file (append a "Pre-flight counts" section when run).

### Phase 2 status (tooling written 2026-12; awaiting credentials to run)

All tooling is read-only against Firebase and lives in `scripts/migration/`:

| Script | Purpose | Requires |
|---|---|---|
| `schema.sql` | Target Postgres DDL, derived from the real document shapes on `main` | Applied to the Supabase project in Phase 0/1 |
| `transforms.mjs` | Pure field mappings Firestore→Postgres; unit-tested (11 tests) | — |
| `preflight-counts.mjs` | Per-collection document counts (incl. `replies`/`audit` subcollections) + Storage file count/bytes/md5 manifest → JSON | `FIREBASE_*` env vars (owner-supplied) |
| `export-firestore.mjs` | Full NDJSON export per table + `manifest.json` + `storage-manifest.json`; redacts `posts.storageOwnerHash` (ownership HMAC — secure separate restoration remains unimplemented) | `FIREBASE_*` env vars |
| `import-postgres.mjs` | Idempotent NDJSON→Postgres import (`ON CONFLICT (id) DO UPDATE`); `--dry-run` validates rows with no database | `SUPABASE_DB_URL` (server-side only) |
| `verify-storage.mjs` | Compares every object against the source manifest (exists, exact bytes, md5) and with `--download` re-downloads each from the target | `FIREBASE_*` + optional `TARGET_*` |

**Pre-flight counts — TO BE RECORDED.** These numbers cannot be produced without
the service-account credentials and will be appended here, verbatim from the
manifest, the first time `preflight-counts.mjs` is run:

```
(pre-flight manifest pending — run:
  node scripts/migration/preflight-counts.mjs --out docs/migration-preflight.json
with FIREBASE_* env vars set locally; never commit the credentials)
```

The import must match the manifest exactly: per-table row counts, per-object
byte sizes, and md5 hashes. `internal_login_rate_limits` is excluded by design
(disposable, self-expiring).
2. Migrate all live content: posts, replies, messages, events, RSVPs, products,
   gallery assets, ai agents, reports, audit log, agreement acceptances.
3. Do **not** migrate `internal_login_rate_limits` (self-expiring, disposable).
4. Media: re-download every migrated object from the new storage and compare byte
   sizes; verify the authenticated media route serves each.
5. Integrity spot-checks: 10 random posts render; one thread's replies intact; one
   event + RSVP; one gallery image; one report with its audit trail.
6. **Chat key reproduction:** the shared room key derivation (`lib/chat-key.ts`) must
   produce identical keys against the new backend, or existing encrypted history
   becomes unreadable. Test this before any cutover; it is the highest-blast-radius
   item in the plan.
7. Brief write-freeze during the final delta sync (minutes, given current traffic).

## 6. Rollback

- The Firebase project stays intact and untouched for **30+ days after cutover**.
- Rollback = revert the cutover PR and redeploy on Vercel (instant); no data loss
  because the old store was never deleted.
- Only after the 30-day soak does anyone close or downgrade the Firebase project.

## 7. Risks

- **Semantic drift** Firestore → Postgres (timestamps, arrays, `serverTimestamp`):
  mitigated by concentrating semantics in `lib/repo/*`.
- **Chat key reproduction** (see checklist item 6).
- **Test-suite churn:** every route test's `firebase-admin` mock changes; budgeted
  in Phase 3.
- **Sequencing:** do not begin Phase 2+ before the Vercel go-live (DNS, CSP PR #24,
  provider verification) is complete. One change stream at a time.
- **Vendor lock-in direction:** agent system prompts are plain strings and portable
  to any provider; document this in the runbook so the community's tooling survives
  any future vendor decision.
- **Target storage verification:** `verify-storage.mjs` currently uses Firebase Admin.
  Supabase S3-compatible verification remains unimplemented and needs an owner-approved approach.
