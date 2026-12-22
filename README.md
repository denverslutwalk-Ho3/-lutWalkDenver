# $lutWalk Denver — Android Community Hub

A native Android rewrite (Kotlin + Jetpack Compose + Material 3) of the `$lutWalk Denver` community hub originally built with Next.js.

## Mission

SlutWalk Denver is a survivor-led collective advancing sex worker rights, bodily autonomy, safety, visibility, solidarity, and public accountability through care, direct action, education, mutual aid, and community media.

## Features Ported

- **Public pages**: Home, About, Donate (external Rouge Support Network link), Privacy Policy, Terms of Service, and Accessibility Statement.
- **Role-separated sign-in**: Mutually exclusive Member (30-day) and Organizer/Admin (8-hour) sessions stored in DataStore, with constant-time password comparison and a 10-attempt / 15-minute rate limit. When `MEMBER_PASSWORD` or `ADMIN_PASSWORD` are unset in `.env`, a clearly labeled local preview option is shown so all screens can be explored.
- **Community Bulletin**: Pinned-first discussions, live search and category filters (`announcements`, `organizing`, `mutual-aid`, `education`, `events`, `community-care`, `general`), persistent thread detail view with replies, Android Photo Picker image attachments (no storage permission required), and post/reply reporting.
- **Community Agreement**: Shared expectations recorded with role, version, and timestamp.
- **Calendar**: Month grid highlighting today in `America/Denver`, upcoming events list, event details modal, role-level RSVP, `.ics` export via Android `FileProvider` Share Sheet, and Google Calendar intent link.
- **Member Chat**: Local room storing messages encrypted with AES-256-GCM using a shared room key (explicitly disclosed as shared-room encryption, not end-to-end encrypted).
- **AI Peer-Support Assistant**: One-on-one in-memory conversation using the shared Anchor / Mirror / Reframe / Rapport guardrails and crisis resources (`988`, `911`, Colorado Crisis Services `1-844-493-8255` / text `TALK` to `38255`). Calls the Mistral API (`MISTRAL_API_KEY`) when configured via the AI Studio Secrets panel (`.env`).
- **Archive & Shared Gallery**: Bundled historical posters, flyers, photos, and PDF zines accessible offline via `res/drawable/` and `assets/zines/` (`FileProvider`), plus admin-uploaded items grouped by category.
- **Store / Zines**: Category filtering, product details modal, Rouge Support Network donation links for zines, and organizer email intents.
- **Admin Dashboard**: 7 tabs covering Statistics, Moderation (pin/unpin/delete), Restricted Report Queue (with status transition guards, required resolution notes, and audit trail), Events CRUD (with archive/restore), Products CRUD, AI Assistant Agents CRUD, and Archive/Gallery Uploads (Photo Picker and PDF `OpenDocument`).

## Architecture & Tech Stack

- **UI**: Jetpack Compose, Material 3 (deep magenta, burgundy, obsidian, cream, gold palette), bundled `Archivo` and `DM Sans` fonts, edge-to-edge layout, adaptive `NavigationBar` / `NavigationRail` + Drawer, minimum 48dp touch targets.
- **State & Navigation**: `HubViewModel` + `StateFlow`, type-safe Navigation Compose (`@Serializable` routes).
- **Storage**: Room SQLite (`AppDatabase`, KSP) for community data and DataStore Preferences (`SessionStore`) for sessions and rate limiting.
- **Network & Crypto**: `MistralClient` (`HttpURLConnection` HTTPS), `ChatCrypto` (AES-256-GCM via `javax.crypto`).
- **Testing**: JVM unit tests in `app/src/test/java/com/example/DomainHelpersTest.kt`.

## Secrets Configuration

Add optional keys in the **Secrets panel in AI Studio** (mapped to `.env` via the Secrets Gradle Plugin):

- `MEMBER_PASSWORD` — enables password-gated member sign-in.
- `ADMIN_PASSWORD` — enables password-gated organizer sign-in.
- `AUTH_SECRET` — seed for the shared AES-256-GCM chat room key.
- `MISTRAL_API_KEY` — enables live responses in the AI assistant screen.
- `MISTRAL_MODEL` — optional Mistral model override (defaults to `mistral-small-latest`).

## Known Limitations

- **Local-only storage**: This standalone Android build stores posts, replies, messages, events, products, gallery uploads, reports, and agreements on-device in Room rather than a remote Firestore/Supabase backend.
- **Shared-password auth**: Preserves the original role-level shared-password model rather than individual user accounts.
- **Chat encryption**: AES-256-GCM uses a shared room key and is not end-to-end encrypted.
- **No Supabase provider bridge**: The optional web Supabase Auth bridge was omitted in this native rewrite.
- **APK secret extraction**: Any third-party API key compiled into an Android APK via `BuildConfig` can be extracted by decompiling the APK; do not share APKs publicly if they contain live keys.
