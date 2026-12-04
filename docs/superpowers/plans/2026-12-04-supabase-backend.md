# Supabase Backend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Firebase with Supabase so users can sign in and their data is saved.

**Architecture:** A new `SupabaseBookMyTurfRepository` implements the existing `BookMyTurfRepository` interface. Postgres row-level security and database functions enforce the rules. Screens stay unchanged.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose, supabase-kt 3.x (auth, postgrest) with Ktor Android engine, kotlinx-serialization, Supabase CLI via `npx supabase`, Node 24 for backend tests.

**Spec:** `docs/superpowers/specs/2026-12-04-supabase-backend-design.md`

## Global Constraints
- Project root: `C:\Users\mangu\Desktop\bmb-kotlin`. Do not change `bmb` or the Downloads folder. Never push to GitHub.
- Supabase project `bookmyturf`, organisation `kvlthfejdopvdzgdqgqn`, region `ap-south-1`, free plan.
- Package `com.bookmyturf.app.ktdev`.
- `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `GOOGLE_WEB_CLIENT_ID` come from `local.properties` into `BuildConfig`.
- Service-role key and database password never enter the app, the source files or the chat.
- Never type or store the user's account password.
- Payments stay simulated (`DEMO_UPI`, `DEMO_PAID`, transaction id `BMT-DEMO-[A-Z0-9]{8}`).
- Booking total = (sum of hourly prices + 20) × 1.18. Duration 1 to 4 hours.
- Booking dates: today to today + 6, `Asia/Kolkata`.

## Review Focus
1. Two users book the same hour at once: one succeeds, one gets "This slot was just booked". (Task 4)
2. A user calls the API directly to set `is_admin` or read others' bookings: refused or empty. (Tasks 1, 4)
3. No network during booking: an error shows, no success screen. (Task 4)
4. Expired session after days closed: refreshes, or returns to the login screen without a crash. (Task 2)
5. Past hour or wrong amount sent by the app: server rejects or recalculates. (Task 4)

## Files
- `supabase/migrations/0001_core.sql`: profiles, turfs, favorites, `is_admin()`
- `supabase/migrations/0002_booking.sql`: slot_overrides, settings, bookings, reservations, notifications
- `supabase/migrations/0003_tournaments.sql`, `0004_admin.sql` (offers, reviews, admin functions)
- `supabase/seed.sql`: sample venues and tournaments
- `supabase/tests/*.test.mjs`: backend tests with `node --test`, two throwaway users, deletes only its own rows
- `app/src/main/java/com/bookmyturf/app/data/SupabaseBookMyTurfRepository.kt`, `SupabaseRows.kt` (serializable row classes and mappers)
- Modify: `app/build.gradle.kts`, `build.gradle.kts`, `BookMyTurfApplication.kt`, `ui/AppViewModel.kt`, `ui/screens/AuthScreens.kt`
- Delete at the end: `FirebaseBookMyTurfRepository.kt`, `res/values/firebase_from_apk.xml`

---

### Task 1: Project, core tables, security
**Produces:** `profiles(id uuid pk → auth.users, name, phone, email, location, is_admin bool, disabled bool)`; `turfs(id text pk, name, city, area, sports text[], price_per_hour int, rating numeric, distance_km numeric, description, facilities text[], is_indoor bool, active bool, visual_seed int, image_urls text[], opening_hour int, closing_hour int)`; `favorites(user_id, turf_id)`; SQL `is_admin() returns boolean`.

- [ ] `git init` and commit the current code (`local.properties`, `build.log` ignored).
- [ ] Create the project with `npx supabase projects create`. The database password is random and kept in a git-ignored `.env`. Then `npx supabase link`.
- [ ] Write `supabase/tests/core.test.mjs`: a new user gets a profile row; updating own `is_admin` fails; user B reads no favorites of user A; a normal user cannot insert a turf. Run: fails (no tables).
- [ ] Write `0001_core.sql` with RLS on all tables and a trigger that creates the profile on signup. Users may update only `name`, `phone`, `location`.
- [ ] `npx supabase db push`, load `seed.sql`, run `node --test supabase/tests/`: passes. Commit.

### Task 2: Sign-in and profile
**Consumes:** `profiles`.
**Produces:** in `SupabaseBookMyTurfRepository`: `signIn(email, password): CloudSession`, `signInWithGoogle(idToken): CloudSession`, `restoreSession(): CloudSession?`, `register(profile: UserProfile, password): CloudSession`, `resetPassword(email)`, `signOut()`, `saveProfile(profile)`, `refresh()`, `errors: SharedFlow<String>`. `CloudSession(profile, admin)` keeps its shape.

- [ ] Guide the user to create the Google Web and Android OAuth clients (SHA-1 in spec), then enable the Google provider in Supabase. The user enters the client secret in the dashboard.
- [ ] Add dependencies, serialization plugin and `BuildConfig` fields. Run `.\gradlew.bat :app:assembleDebug`: succeeds.
- [ ] Add a unit test `profileRowMapsToUserProfile`: row `("A","9","a@x.com","V")` maps to `UserProfile("A","9","a@x.com","V")`. Run: fails.
- [ ] Implement the methods above. Other interface members return empty flows until their task. A disabled account is signed out with "This account has been disabled. Contact the administrator."
- [ ] Switch `BookMyTurfApplication`, `AppViewModel` and `AuthScreens` to the new class and client ID.
- [ ] Tests pass; `installDebug`; user signs in with Google on the phone; row appears in `profiles`. Reopen app: still signed in. Commit.

### Task 3: Venues and favorites
**Consumes:** `turfs`, `favorites`, `refresh()`.
- [ ] Unit test `turfRowMapsToTurf` (unknown sport name is skipped). Run: fails.
- [ ] Implement `turfs` flow, `toggleFavorite`, and call `refresh()` on app resume and after each write.
- [ ] Tests pass; on phone, venues show and a favorite survives restart. Commit.

### Task 4: Slots, bookings, notifications
**Produces:** SQL `create_booking(p_turf_id text, p_day date, p_start_hour int, p_duration int, p_transaction_id text) returns bookings`; `cancel_booking(p_booking_id text)`; `reservations` unique `(turf_id, day, hour)`. No direct insert on bookings or reservations.
- [ ] Write `booking.test.mjs`: amount for one 1000 hour is 1203.60; two parallel calls give exactly one success; past hour, day+7, duration 5 and a blocked slot are rejected; B cannot read or cancel A's booking; cancel frees the hour. Run: fails.
- [ ] Write `0002_booking.sql`. Push. Tests pass.
- [ ] Implement `createBooking`, `cancelBooking`, `markNotificationsRead`, slot overrides.
- [ ] In `AppViewModel.processDemoPayment`, remove the fake `getOrElse` booking. On failure set `PaymentState.FAILED` and `paymentErrorMessage`.
- [ ] Phone check: book, restart, see booking; airplane mode shows an error. Commit.

### Task 5: Tournaments
**Produces:** SQL `register_tournament(p_tournament_id text, p_team text, p_captain text, p_phone text, p_transaction_id text)`; `set_registration_status(p_id text, p_status text)` (admin).
- [ ] Write `tournament.test.mjs`: second registration by the same user fails; a full tournament rejects; closed deadline rejects; normal user cannot change status. Run: fails.
- [ ] Write `0003_tournaments.sql`, implement the four tournament members. Tests pass, phone check, commit.

### Task 6: Admin, offers, reviews, settings
**Consumes:** `is_admin()`.
- [ ] Write `admin.test.mjs`: normal user cannot write turfs, offers, settings or disable a user; admin can. Run: fails.
- [ ] Write `0004_admin.sql`; implement `upsertTurf`, `setTurfActive`, `deleteTurf`, `updateOperations`.
- [ ] Mark the user's account admin by SQL. Tests pass; phone check of admin screens. Commit.

### Task 7: Remove Firebase
- [ ] Delete the Firebase repository, the settings XML and Firebase dependencies. Move `emptyOperations()` to `Operations.kt`.
- [ ] `.\gradlew.bat :app:testDebugUnitTest :app:installDebug` succeeds; `node --test supabase/tests/` passes; `grep -ri firebase app/src/main` finds nothing. Commit.
