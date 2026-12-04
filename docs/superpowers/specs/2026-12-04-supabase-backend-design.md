# Supabase backend for BookMyTurf

## Why
The owner has no access to the existing Firebase project, so Google sign-in cannot be set up.
They need a backend they control, where users can sign in and their data is saved.

## Goals
- Google sign-in on the owner's phone through Supabase.
- A profile row is saved on first sign-in.
- Every feature that now uses Firebase works on Supabase: venues, favourites, slots,
  bookings, notifications, tournaments, registrations, offers, reviews, settings, admin tools.

## Not included
- Real payments (they stay simulated).
- Copying old Firebase data.
- Photo file uploads (venues keep using image links, up to 4).
- Visual changes to the app.

## Approaches
1. **Replace the repository class (chosen).** Write `SupabaseBookMyTurfRepository` against the
   existing `BookMyTurfRepository` interface. Screens stay as they are.
2. Rewrite the data layer and screens together. More work and more risk, with no benefit to the user.
3. Fix Firebase instead. Not possible without access to a Firebase project.

## Design
**Project:** new free Supabase project `bookmyturf` in the owner's organisation, region Mumbai (`ap-south-1`).
SQL migrations live in `supabase/migrations/`.

**Sign-in:** the app keeps Android Credential Manager. It sends the Google ID token to Supabase Auth.
The owner creates, in their own Google Cloud project, a Web OAuth client (added to Supabase) and an
Android OAuth client with package `com.bookmyturf.app.ktdev` and SHA-1
`5C:9E:B4:17:BF:04:B6:D8:6D:69:99:DD:93:BB:9E:90:01:01:59:5D`.

**Tables:** `profiles`, `turfs`, `favorites`, `slot_overrides`, `bookings`, `reservations`,
`notifications`, `offers`, `reviews`, `tournaments`, `tournament_registrations`, `settings`.
- `reservations` has one row per venue, day and hour, with a unique key, so a slot cannot be booked twice.
- Booking, cancelling and tournament registration are database functions, each all-or-nothing.
  The server calculates the amount.
- Row-level security on every table: users see only their own bookings, favourites, notifications
  and registrations. Only admins change venues, offers, tournaments and settings.
- Admin is a flag that users cannot edit. The owner's account is marked admin by SQL.
- Sample venues and tournaments are loaded as starting data.

**App:** the Supabase URL and public (anon) key are read from `local.properties`.
The secret service key and the database password never go into the app.
Data reloads after each change and when the app returns to the screen. No live sync between phones.

**Behaviour change:** today a failed booking still shows "success" with a fake booking
(`AppViewModel.processDemoPayment`). It will show the error instead.

**Email and password screens:** they stay and use Supabase email sign-in.

## Order of work
1. Project, tables and security rules.
2. Google and email sign-in, profile saved. Check on the phone.
3. Venues and favourites.
4. Slots, bookings, notifications.
5. Tournaments.
6. Admin tools, offers, reviews, settings.
7. Remove Firebase.

## Done when
- The owner signs in with Google on the phone and sees their row in Supabase.
- A booking survives closing the app, and the same slot cannot be booked twice.
- A second account cannot read the first account's bookings.
- Existing unit tests pass.
