# SlutWalk Denver Community Hub

## Mission and purpose

SlutWalk Denver is a survivor-led collective advancing sex worker rights, bodily autonomy, safety, visibility, solidarity, and public accountability. Through care, direct action, education, mutual aid, and community media, we build a dignified space where people can participate without shame or coercion.

This hub supports public information and policy pages alongside member-only organizing, mutual aid, events, media, and support. The mission emphasizes ongoing consent and dignity; current access, privacy, and third-party-processing limitations are documented in the [privacy policy](app/privacy/page.tsx) and [community agreement](app/community-agreement/page.tsx).

The application is a Next.js community website for public organizing information and a private, shared-password member area. It combines public education and policy pages with a protected community bulletin, events, gallery, archive, chat, store, reporting, and optional AI-assisted support.

The application is intended for the SlutWalk Denver community and organizers. It uses role-level shared passwords rather than individual member accounts.

## Project status

This section records the development sequence agreed for the site. It describes the code in this repository, not a live deployment.

| # | Step | Status |
|---|---|---|
| 1 | Understand the existing architecture | Done — documented under [`docs/project-inventory/`](docs/project-inventory/00-index.md) |
| 2 | Improve the Bulletin layout | Done |
| 3 | Add categories for existing discussions | Done — category helper in `lib/forum-categories.ts`, category filter on `/bulletin` |
| 4 | Add persistent individual thread pages | Done — `/bulletin/[id]` |
| 5 | Add pagination and search | Partly done — the gallery API uses `lib/gallery-pagination.ts`; a discussion search helper (`lib/discussion-search.ts`) and the category helper are unit-tested, but the bulletin interface has no search box yet. Wiring search into the bulletin is the next step. |
| 6 | Establish community agreements | Done — `/community-agreement` and the `communityAgreementAcceptances` collection |
| 7 | Build reporting and moderation workflows | Initial implementation done — report reasons and statuses in `lib/reporting.ts`, `/api/reports`, and the admin report queue with audit entries |
| 8 | Evaluate individual member accounts | Deferred until the community requires individual identity and permissions |
| 9 | Complete independent testing and deployment review | In progress — CI exists and the app is serving on Vercel (`lut-walk-denver.vercel.app`); custom-domain DNS/TLS, live sign-in diagnostics, and an independent security review are outstanding |
| 10 | Migrate data and storage from Firebase (US) to Supabase (EU) — see [`docs/migration-plan.md`](docs/migration-plan.md) | In progress — Phase 0 (Supabase project and owner-supplied Vercel values) is unverified; Phase 2 tooling, the started repo layer, and Phase 3 posts/events routes are present; the remaining domains and storage cutover are pending. Phase 5 shared-password auth is unchanged and the optional Supabase provider bridge exists but remains an open community decision; production cutover and Firebase removal are pending. |

### Project constraints

- Preserve accessible mobile layouts.
- Until the cutover completes, preserve compatibility with existing Firestore posts and reply subcollections; after the cutover, all data lives in Supabase Postgres with a 30-day rollback window.
- Keep the shared-member and organizer authentication model.
- Do not add an external search dependency.
- Do not create public member profiles.
- Make surgical changes instead of replacing working systems.

## Technology stack

The checked-in application currently uses:

| Technology | Version in the lockfile | Purpose |
|---|---:|---|
| Next.js | 15.5.29 | App Router pages, layouts, API routes, middleware, redirects, headers, and production builds |
| React | 19.2.8 | Browser components and interactive UI |
| React DOM | 19.2.8 | React rendering integration used by Next.js |
| TypeScript | 5.9.3 | Strict application and test typing |
| Node.js | 22 or newer | Required server/runtime version |
| npm | Lockfile v3 | Dependency installation and project scripts |
| Firebase Admin | 14.5.1 | Server-side Firebase initialization, Firestore, and Storage access |
| Supabase JS | 2.121.0 | Optional client sign-in widget and server-side token verification for the `/login` provider bridge |
| Vitest | 5.1.0 | Unit and route tests |
| Playwright | 1.65.1 | Browser, route, authentication, responsive, and accessibility tests |
| axe-core through `@axe-core/playwright` | 4.14.0 | Automated accessibility checks |
| JSDOM | 24.1.3 | Browser-like unit-test environment |

Versions above are the locked versions from `package-lock.json`, not only the ranges in `package.json`. Node 22 is pinned by `.nvmrc` and `package.json`'s `engines` field.

The UI uses custom React components and custom CSS in `app/globals.css`. No separate UI component library or CSS framework is installed. There is no client-side Firebase SDK: all Firebase access (Firestore and Storage) happens server-side through Firebase Admin. The former client-side SDK and provider sign-in bridge were removed during the Firebase-to-Postgres migration (see [`docs/migration-plan.md`](docs/migration-plan.md)).

External integrations implemented in the source are Firebase Admin with Cloud Firestore and Firebase Storage (being migrated to Supabase Postgres/Storage — see step 10 above), the optional Supabase Auth sign-in bridge on `/login`, and a server-to-Mistral HTTP API for `/ai-chat`. Their live availability is not established by this repository alone. `APIFY_API_TOKEN` appears only in `.env.example`; no application code reads it.

## Application features

### Public pages

- Landing page `/`
- `/about` and `/donate`
- `/privacy`, `/terms`, and `/accessibility` policies
- `/login` member sign-in and `/admin-login` organizer sign-in

### Member community

Signed-in members and organizers can reach:

- **Bulletin** (`/bulletin`): posts, pinned posts, a category filter (announcements, organizing, mutual aid, education, events, community care), replies, reporting a post, and persistent thread pages at `/bulletin/[id]`
- **Community agreement** (`/community-agreement`): acceptance is recorded with role and timestamp
- **Calendar** (`/calendar`): month view, upcoming events, role-level RSVPs, `.ics` download, and a Google Calendar link
- **Community gallery** (`/community`): shared gallery of member-visible images
- **Archive** (`/archive`): uploaded archive items plus bundled historical media served by an authenticated route
- **Chat** (`/chat`): a shared room encrypted in the browser (see the privacy limitation below)
- **AI chat** (`/ai-chat`): optional assistant that needs `MISTRAL_API_KEY`
- **Care** (`/care`): organizing, education, and care resources; the former `/organizing` and `/education` URLs redirect here
- **Shop** (`/shop`): product listings, with zine copies and submissions coordinated by organizers

### Administrator dashboard

The `/admin` route provides organizer controls for:

- Community statistics
- Content moderation controls and the restricted report queue
- Bulletin posts and replies
- Events and event archiving
- Products and product images
- Community and archive gallery uploads
- AI assistant agent prompts

Route and API details, including redirects and access rules, are in the [route reference](docs/project-inventory/04-route-api-reference.md).

## Architecture

This is a server-rendered Next.js App Router application rather than a static-export site.

- `app/` contains layouts, pages, shared components, and API route handlers.
- `app/components/` contains the shared header, footer, and password form.
- `app/api/` contains same-origin backend endpoints.
- `middleware.ts` runs on the Node.js runtime and checks protected page access before rendering.
- `lib/` contains authentication, session validation, password handling, Firebase, storage, chat, calendar, AI, reporting, and validation helpers.
- Firestore is accessed only through Firebase Admin from server code.
- Firebase Storage files are served through authenticated `/api/storage` URLs or the allowlisted `/api/archive-media/[filename]` route.
- React components call `/api/*` endpoints and update their local state.
- `next.config.mjs` sets response headers: a Content-Security-Policy, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, a restrictive `Permissions-Policy`, and `noindex` headers on member and admin paths.
- The browser loads Vercel Analytics and Vercel Speed Insights scripts on all pages, which collect usage and performance data processed by Vercel; there are no advertising trackers. The application also makes direct, disclosed third-party requests when features are used: Supabase processes optional provider sign-in, and Mistral receives `/ai-chat` messages. Firebase Analytics is not used. These distinctions are documented in the [privacy policy](app/privacy/page.tsx).

### Authentication flow

Member and administrator access use separate shared passwords:

1. A visitor opens `/login` or `/admin-login`.
2. `PasswordForm` submits the password to `/api/auth/login` or `/api/auth/admin-login`.
3. The API checks the configured password and the Firestore-backed login rate limit.
4. A signed session token is issued and stored in an HttpOnly cookie:
   - `sw_auth` for members
   - `sw_admin` for organizers
5. Middleware validates the role and password-version claims for protected pages.
6. API routes repeat authorization checks before reading or changing data.
7. Member and administrator sessions are mutually exclusive.

There is no client-side Firebase sign-in. Email/password, Google, and phone
sign-in via Firebase were removed during the Firebase-to-Postgres migration:
provider auth required data sharing with US-hosted infrastructure that did not
align with the project's privacy commitments. An optional **Supabase Auth
bridge** (EU-hosted) re-offers the same three provider methods while keeping
the shared-password flows untouched:

1. `SupabaseSignIn` on `/login` performs the sign-in in the browser with the
   Supabase client and posts the resulting access token to `/api/auth/supabase`.
2. That route verifies the token server-side with the Supabase service-role
   client, applies the same login rate limit, and issues the same signed
   `sw_auth` member session cookie.

**Role boundary:** provider sign-ins only ever receive the member role.
Administrator access stays exclusively behind the shared admin password on
`/admin-login`. The bridge is inert unless `NEXT_PUBLIC_SUPABASE_URL` and
`NEXT_PUBLIC_SUPABASE_ANON_KEY` are configured; providers are enabled in the
Supabase dashboard (phone sign-in additionally requires a Twilio or MessageBird
account), and the production domain must be added to Supabase Auth's redirect
allow-list. Public signup is disabled in the sign-in widget: provider accounts
must be provisioned by an organizer in the Supabase dashboard. To enable member
sign-in, set both public and server enablement flags to `true`, and set trusted
`app_metadata.memberApproved` to `true` for each approved user. The server
rejects unapproved accounts even if public UI configuration is present. The bridge also
honors the member access lock — an unset `MEMBER_PASSWORD` disables provider
sign-in with the same 503 response as the password route.

This is role-level shared-password access, not individual member identity or
account management.

Member sessions are currently configured for 30 days and administrator sessions for 8 hours. Password-version claims invalidate sessions after a password or `AUTH_SECRET` rotation.

### Chat privacy limitation

Chat messages use browser-side AES-GCM encryption with a room key derived from `AUTH_SECRET`. Because the server and every signed-in member can derive the key, this is shared-room encryption rather than end-to-end encryption. It should not be treated as confidential end-to-end private messaging.

Mistral chat sends submitted text to Mistral and is not end-to-end encrypted.

### Media privacy limitation

New uploads are intended to remain private and be retrieved through authenticated API routes. Existing Firebase Storage objects may retain public access from earlier configuration. The bucket, object ACLs, and migration status must be reviewed and verified by the Firebase owner.

## Project structure

The main areas are `app/`, `lib/`, `assets/community-media/`, `public/`, `scripts/`, `tests/`, `docs/`, and `.github/workflows/`. The complete file and folder map is in the [project inventory](docs/project-inventory/02-file-folder-inventory.md). Generated `node_modules/` and `.next/` directories are not source files.

## Local development

### Prerequisites and setup

Requires Node.js 22 or newer and npm. Copy `.env.example` to `.env.local` and set local values without committing secrets. Optional Firebase Admin credentials enable data and media features; an optional Mistral API key enables `/ai-chat`.

```bash
npm ci
cp .env.example .env.local
npm run dev
```

The development server uses `http://localhost:3000` by default. `npm ci` installs the exact versions in `package-lock.json`.

### Checks

Run `npm run lint`, `npx tsc --noEmit`, `npm test`, `npm run build`, and `npm run test:e2e`. Additional browser commands and the manual authentication smoke test are documented in [AGENTS.md](AGENTS.md) and `scripts/test-auth.sh`; never commit passwords.

## Environment variables

`.env.example` is the placeholder reference for all local configuration. Required authentication variables are `AUTH_SECRET`, `MEMBER_PASSWORD`, and `ADMIN_PASSWORD`; there are deliberately no fallback passwords. Firebase Admin, optional Supabase and Mistral integrations, and development variables are documented in `.env.example` and the deployment runbook.

Never commit actual passwords, signing secrets, service-account keys, or API keys. Do not prefix passwords, signing secrets, Firebase private keys, or API keys with `NEXT_PUBLIC_`.

## Firestore data

The application code uses these collections:

- `posts` and `posts/{id}/replies`
- `messages`
- `events`
- `products`
- `galleryAssets`
- `aiAgents`
- `reports` and `reports/{id}/audit`
- `communityAgreementAcceptances`
- `internal_login_rate_limits`

RSVP values are keyed by shared role rather than individual identity. Agreement acceptances store role and acceptance metadata, not public member profiles. Report records store the reason and moderation status, and audit entries record moderation changes.

### Stored media behavior

- Post images are uploaded during post creation under a post-specific path (`posts/{postId}/{timestamp}-{filename}`).
- Images in the former shared `posts/` folder are retained when a post is deleted, because the app cannot prove they belong to that post; clean those up separately if needed.
- Product image cleanup only touches stored product paths (`products/...`) and legacy `/api/storage?path=products/...` URLs. Unrelated external image URLs are never deleted.
- Firebase Storage and Firestore do not share a transaction. Product image cleanup runs before the metadata change: if Storage cleanup fails the metadata is left alone, and if the later Firestore write fails the API reports that the old image was already removed and metadata may need manual repair.
- Legacy RSVP arrays are normalized to the role-keyed shape the next time an event receives an RSVP.

## Testing and CI

Vitest unit tests cover authentication helpers, password and session versions, login throttling, AI validation, storage paths and cleanup, calendar exports, forum categories, discussion search, gallery pagination, reporting, and API route authorization.

Playwright tests cover:

- Public and protected route behavior
- Member and administrator session boundaries
- Responsive layouts
- Accessibility with axe-core
- Archive and upload restrictions
- Admin-only actions
- Navigation and focus behavior

The CI workflow in `.github/workflows/ci.yml` installs Node.js 22 and locked dependencies, installs Chromium and WebKit, then runs lint, the TypeScript check, unit tests, a production build, the end-to-end tests (excluding the accessibility spec), and the protected-page accessibility tests. It uses a read-only repository token and a CI-only `AUTH_SECRET` placeholder.

CI verifies the code only. It does not deploy, and passing local or CI checks does not verify live Firebase, Mistral, DNS, TLS, hosting, or production Storage ACL configuration.

## Deployment

The app requires a Node.js 22+ server runtime on Vercel; it is not a static export. GitHub, Vercel, Firebase, and Porkbun are the current hosting dependencies; Apify is reserved only. Account setup, DNS, secrets, verification, and rollback are in the [deployment runbook](docs/deployment-runbook.md).

The direct Vercel deployment is serving on `lut-walk-denver.vercel.app`. The canonical `slutwalkdenver.gay` endpoint is DNS-reachable but has a certificate hostname mismatch and redirects through `www` in the current configuration. The older `lut-walkdenver.vercel.app` hostname returns `404 DEPLOYMENT_NOT_FOUND`. See [sign-in diagnostic evidence](#sign-in-diagnostic-evidence) for host-specific results. A live homepage does not verify sign-in, Firestore, Storage, DNS, TLS, or secret access.

## Follow-up tasks

### Sign-in diagnostic evidence

| Fact | Evidence | What it rules out |
| --- | --- | --- |
| App is alive and serving | `GET /api/auth/session` → 200 on `lut-walk-denver.vercel.app` | A dead/broken deployment |
| `MEMBER_PASSWORD` and `ADMIN_PASSWORD` are **set** | `memberLoginConfigured: true, adminLoginConfigured: true` | "Passwords missing" as the cause |
| `AUTH_SECRET` and Firebase Admin presence checks pass | `authSecretConfigured: true, firebaseAdminEnvConfigured: true` | Missing shared auth secret or empty Firebase Admin variable names as the immediate cause |
| The direct deployment host works | `lut-walk-denver.vercel.app` returns 200 for `/` and `/login` | Host-level application routing |
| Custom-domain and older-host routing remains broken | `lut-walkdenver.vercel.app` returns 404; `slutwalkdenver.gay` has a TLS hostname mismatch | Domain and certificate configuration remain incomplete |

Scope: public evidence was verified against `lut-walk-denver.vercel.app` and `slutwalkdenver.gay` on 2026-12-22. Configuration-presence flags rule out empty values but do not verify a live Firestore transaction or Firebase private-key validity. Login POSTs were not re-run because they write rate-limit records and no password or credential was provided.

Account-owner and deployment tasks, in order:

1. Finish custom-domain DNS and HTTPS using the exact Vercel records; preserve unrelated DNS records and do not change nameservers.
2. Provision distinct member/admin passwords and a high-entropy `AUTH_SECRET` as server-only Vercel secrets; replace exposed shared passwords, then verify role boundaries, sessions, rate limits, Firestore, and authenticated media.
3. Confirm the Firebase project, least-privilege Admin credentials, rate-limit TTL, trusted proxy handling, and non-production reads/writes; do not broaden IAM to bypass failures.
4. Inventory Storage objects and public ACLs; back up and approve migration, verify private uploads and recovery, and configure optional integrations only when enabled.
5. Record go-live and rollback checks, including domain routing, media privacy, and the absence of secrets in browser bundles and logs.

## Contributing and maintenance

1. Preserve the shared-password, role-separated authentication model unless requirements and security review explicitly change it.
2. Keep API authorization server-side; do not rely only on middleware or hidden UI controls.
3. Preserve existing Firestore fields and subcollections for compatibility.
4. Do not make storage objects public or expose private member media.
5. Keep validation at API boundaries.
6. Run lint, type checking, unit tests, and the relevant build or browser tests. Report which checks actually ran; a check that could not run is not a passing check.
7. Treat hosting and production secrets as deployment configuration, not application changes.

For route or feature changes, update the relevant API tests and browser coverage rather than weakening existing checks. Keep this README, `AGENTS.md`, and the deployment runbook consistent with the behavior you change.

## Documentation

- [`docs/deployment-runbook.md`](docs/deployment-runbook.md) — Vercel deployment runbook: GitHub↔Vercel connection, secret handling, Firebase readiness, Porkbun DNS, verification, troubleshooting, and rollback
- [`docs/decisions/provider-sign-in-ratification.md`](docs/decisions/provider-sign-in-ratification.md) — open community decision: ratify, enable, or remove the optional Supabase provider sign-in bridge
- [`docs/project-inventory/00-index.md`](docs/project-inventory/00-index.md) — full project inventory: overview, file and folder inventory, feature inventory, route and API reference, data flow, auth and security, dependency reference, architecture diagrams, maintenance register, and a beginner guide
- [`AGENTS.md`](AGENTS.md) — operating standard and verification commands for anyone changing the repository
- [`LICENSE.txt`](LICENSE.txt) — license and terms of use

## Security notes

- Session cookies are HttpOnly and signed with `AUTH_SECRET`; the `Secure` flag is set in production.
- Password verification is constant-time.
- Password rotation revokes prior sessions through password-version claims.
- Member and admin cookies and roles are kept separate.
- Protected APIs repeat session authorization.
- Login rate limiting is backed by Firestore (10 attempts per address and role in a 15-minute window) and fails closed if unavailable.
- Admin-only operations require the admin role.
- Uploaded files are type-, size-, folder-, and role-validated.
- Private media retrieval requires a signed-in session.

These controls have been implemented and partly tested locally. They are not evidence of a live production security audit.
