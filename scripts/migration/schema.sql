-- Migration target schema (Phase 1 deliverable, finalized from real Firestore
-- document shapes on main). See docs/migration-plan.md.
--
-- Principles:
--   * Firestore auto-IDs are preserved as text primary keys so existing links
--     and report targets keep working.
--   * Timestamps become timestamptz.
--   * Embedded document maps/arrays (reactions, RSVPs) become JSONB so the
--     application code shape does not change.
--   * Never store anything in the client: every table is read/written only by
--     server-side code via the migration target stack.

create table posts (
  id                text primary key,
  title             text not null,
  text              text not null,
  category          text not null default 'general',
  image_url         text,
  storage_path      text,
  -- Internal upload-ownership HMAC. Must migrate (delete protection depends on
  -- it) but must never be returned by any API route, matching current behavior.
  storage_owner_hash text,
  pinned            boolean not null default false,
  reactions         jsonb not null default '{}'::jsonb,
  reply_count       integer not null default 0,
  created_at        timestamptz not null,
  last_activity_at  timestamptz
);

create table post_replies (
  id            text primary key,
  post_id       text not null references posts (id) on delete cascade,
  -- Role-derived label ('Member'/'Organizer'), never a member identity.
  sender        text not null,
  text          text not null,
  created_at    timestamptz not null
);
create index on post_replies (post_id, created_at);

create table messages (
  id            text primary key,
  sender        text not null,
  text          text not null,          -- ciphertext when encrypted = true
  encrypted     boolean not null default false,
  created_at    timestamptz not null
);
create index on messages (created_at);

create table events (
  id            text primary key,
  title         text not null,
  date          text,                   -- display string, preserved as-is
  time          text,
  location      text,
  description   text,
  archived      boolean not null default false,
  -- Embedded RSVP map keyed by role ({member: {status, updatedAt}, ...}).
  rsvps         jsonb not null default '[]'::jsonb,
  created_at    timestamptz not null
);

create table products (
  id            text primary key,
  name          text not null,
  description   text,
  price         numeric not null default 0,
  image_url     text,
  storage_path  text,
  category      text,
  stock         integer,
  created_at    timestamptz not null
);

create table gallery_assets (
  id            text primary key,
  title         text not null,
  description   text,
  collection    text,
  category      text,
  image_url     text,
  storage_path  text,
  content_type  text,
  created_at    timestamptz not null
);

create table ai_agents (
  id            text primary key,       -- includes the built-in 'default'
  name          text not null,
  description   text,
  system_prompt text not null,
  created_at    timestamptz
);

create table reports (
  id             text primary key,
  target_type    text not null,
  target_id      text not null,
  parent_post_id text,
  reason         text not null,
  details        text,
  status         text not null default 'open',
  resolution_notes text not null default '',
  reporter_role  text not null,
  created_at     timestamptz not null
);

-- Subcollection: reports/{reportId}/audit/{entryId}. Append-only.
create table report_audit (
  id            text primary key,
  report_id     text not null references reports (id) on delete cascade,
  action        text not null,
  actor_role    text not null,
  created_at    timestamptz not null
);
create index on report_audit (report_id, created_at);

create table community_agreement_acceptances (
  id                 text primary key,
  role               text not null,
  accepted           boolean not null,
  accepted_at        timestamptz not null,
  agreement_version  text not null
);

-- Replaces the internal_login_rate_limits collection. Doc IDs are HMACed,
-- non-reversible address+role keys (unchanged); records are disposable and are
-- deliberately NOT migrated. expires_at backs the TTL-equivalent cleanup job.
create table login_rate_limits (
  address_key       text not null,
  role              text not null,
  attempts          integer not null default 0,
  window_started_at timestamptz not null,
  expires_at        timestamptz,
  primary key (address_key, role)
);
create index on login_rate_limits (expires_at);
