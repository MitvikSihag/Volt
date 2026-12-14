# Volt — Mobile

The primary product surface (see root [PRODUCT.md](../PRODUCT.md): mobile-first, web is
marketing + companion). Scaffolded 2 Sep 2026 in `volt-mobile/`; slice 1 (auth + Log loop) is
in. Spec: [docs/superpowers/specs/2026-09-02-mobile-log-loop-design.md](../docs/superpowers/specs/2026-09-02-mobile-log-loop-design.md).

## Stack (decided at scaffold time)
- **Expo SDK 57 + Expo Router 57 + React Native 0.86 + TypeScript 6 (strict)**. Expo has
  changed: read https://docs.expo.dev/versions/v57.0.0/ before writing code.
- **Server state:** `@tanstack/react-query` with an AsyncStorage persister (24 h cache) so reads
  work offline. **Session state:** one Zustand store persisted to AsyncStorage
  (`src/session/store.ts`) — the source of truth from Start to Save.
- **API:** `openapi-fetch` client over types generated from `backend/docs/api/openapi.yaml`
  (`npm run gen:api` → `src/api/schema.d.ts`, committed). Never hand-write API shapes.
- **Auth:** JWT + rotating refresh in `expo-secure-store` (AsyncStorage on the web dev target);
  one refresh-and-retry on 401 inside the fetch wrapper. Google sign-in via
  `@react-native-google-signin/google-signin` (`src/auth/google.ts` → `POST /api/auth/google`);
  needs a development build — Expo Go does not show it. Forgot/reset/verify flows via
  `volt://reset?token=` and `volt://verify?token=` deep links (`app/reset.tsx`, `app/verify.tsx`,
  `app/(auth)/forgot.tsx`); Today shows a verify line until `me.emailVerifiedAt` is set; Settings →
  Account has Log out and Delete account.
- **Design system:** `src/ui/tokens.ts` mirrors VOLT_DESIGN_SYSTEM.md §2; primitives in
  `src/ui/primitives.tsx` (Numeral, Meta, Mono, Body, Heading, Zone, Hairline, Button,
  Stepper, TierChip, HeaderWash) and `Bolt.tsx`. Fonts: JetBrains Mono (numerals/meta) + Inter (headings/body).
- **Tests:** plain `babel-jest` on pure modules only (`src/**/*.test.ts`). Screens are verified
  visually.

## Commands
```bash
cd mobile/volt-mobile
npm start            # Metro; scan the QR with Expo Go, or press i / a
npm run typecheck    # tsc --noEmit
npm test             # jest (pure modules)
npm run gen:api      # regenerate src/api/schema.d.ts from the backend contract
# Dev client shows "problem loading the project" (it picked a VPN/NAT address)? Point it at localhost:
# xcrun simctl openurl booted "exp+volt://expo-development-client/?url=http%3A%2F%2Flocalhost%3A8081"
LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8 npx expo run:ios   # development build on the simulator (Google sign-in, Live Activity); LANG needed or pod install fails on this Mac
```
Backend for personal testing (**the default since 6 Sep**): the persistent Postgres stack —
`cd backend && ./gradlew bootJar && docker compose up -d --build`. Data survives restarts
(named volumes); the JWT secret lives in gitignored `backend/.env`. Rebuild+restart after
backend changes: `./gradlew bootJar && docker compose up -d --build app`.
H2 `./gradlew bootRun` remains for throwaway dev/tests only (in-memory, wiped, and it
fights the stack for port 8080 — stop one before starting the other).
API base URL: `EXPO_PUBLIC_API_URL` (default `http://localhost:8080`; on a physical phone use
the Mac's LAN IP — the app is offline-first, so away-from-wifi sessions sync when back home).
Google sign-in: `EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID` and `EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID`
(from the Google Cloud OAuth clients; the reversed iOS ID also goes in `app.json` under the
google-signin plugin). Dogfood path is simulator first; a physical phone needs a signed dev
build (free Apple ID, 7-day expiry) or TestFlight.
`.npmrc` sets `legacy-peer-deps` — required for `expo install`.

## Layout
```
volt-mobile/
├── app/                 Expo Router routes
│   ├── _layout.tsx      fonts, QueryClient + persister, auth hydrate + gate, stack
│   ├── (auth)/          login, register (full-screen modal; register honours `useAuth.next`),
│   │                    forgot.tsx (forgot password)
│   ├── (onboarding)/    goal (18), week (19) — runs without a token
│   ├── (tabs)/          Today · Plan · Feed · Rivals · Profile — the five tabs of VOLT_DESIGN_SYSTEM §7
│   │                    (Plan/Feed/Rivals are placeholders; Profile holds the Settings link)
│   ├── workout/         live (Live Lift), picker, finish, summary (also read-only from History)
│   ├── run/             live (Live Run, GPS), save (Save/Edit activity), privacy (bottom sheet)
│   ├── workout/share.tsx Share card (12): 1080×1920 story captured with react-native-view-shot
│   ├── settings.tsx     Settings (22): units, rest default, plates, PR types, privacy, competition
│   ├── exercise/[id].tsx Exercise Detail — About · History · Charts · Records
│   ├── history.tsx      History (lifts + cardio, week groups)
│   ├── (tabs)/profile.tsx  Profile — month calendar with dual dots, totals, links to History and Settings
│   ├── reset.tsx        Reset password (`volt://reset?token=` deep link)
│   ├── verify.tsx       Verify email (`volt://verify?token=` deep link)
│   └── delete-account.tsx Delete account confirmation (Settings → Account)
└── src/
    ├── api/             schema.d.ts (generated), client.ts, queries.ts
    ├── auth/store.ts, google.ts
    ├── session/         reducer.ts (pure, tested), toRequest.ts, pr.ts, store.ts, fromRoutine.ts
    ├── run/             geo.ts (pure, tested: distance, splits, pace, trim, polyline), store.ts, tracker.ts (expo-location + task)
    ├── settings/       store.ts (units, rest, plates, PR types, competition, privacy, share defaults — local),
    │                    units.ts (kg/lb display helpers + platesPerSide, tested)
    ├── onboarding/      store.ts (goal, event date, first-set stopwatch), templates.ts (seeded weeks; `local:<name>` ids)
    └── ui/              tokens.ts, primitives.tsx, Bolt.tsx, LineChart.tsx, RouteArt.tsx (svg), SessionPill.tsx, useNow.ts, field.ts
```

## Offline model (slice 1)
Logging a set never touches the network. The session lives in the persisted store; Save maps
it to one nested `POST /api/workouts`. A failed save leaves the session `unsaved` and Today
shows a retry row. A session is never lost, and never saved twice: every save sends a
`clientId` (the session id; `run-<startedAt>` for recordings), and the server answers a replay
with the row it already stored. The dashboard is fetched with the phone's IANA zone (`?tz=`) so
days and weeks start where the athlete's do.

## Product constraints that shape the code
- Logging speed is sacred: ≤2 taps per set, previous-session prefill, one action in the thumb zone.
- kg is the default unit everywhere; lb is a settings toggle (not built yet).
- Measurement type comes from `Exercise.measurementType`; the logger renders reps / seconds /
  metres from it and maps them to `reps` / `durationSeconds` / `distanceMeters` on save.
- GPS recording must survive backgrounding (Android reliability is a feature, not a bug class).
- Live Activity / lock-screen (rest countdown + tick sets) is v1 scope, not polish.

## Design source of truth
Claude Design project "Volt - App Screens" (26 artboards) — do not invent screens; port them.
The mark is `src/ui/Bolt.tsx` (white split-V polygon, never ember); no wordmark inside the app.
`Meta` defaults to the mid gray `t2` — meaningful metadata never sits at `t3`/`t4` (contrast floor).
Grammar: `#121212` darkness ladder, ember `#FF5A1F` = strength, jade `#31A98D` = endurance,
gold = earned only, mono numerals, grayscale chrome, one number owns each screen.
Muscle figure: `design-screens/body-map/volt-body-map.svg` (locked; recolor via CSS vars).

## Backend follow-ups still open
1. Load and rating endpoints (Today's 842 and split baseline, Summary's load-earned and rating delta).
2. Events entity (race countdown on Today — currently from the local onboarding goal).
3. Plan / week entity (Today's session preview and the Plan tab — currently the local seeded week).
4. Share defaults and the default-visibility setting (local). Each saved activity already
   carries its own `visibility`, `rpe` and `source`.
5. Social phase (Feed, Rivals, Friends, Challenges).
6. Apple sign-in (App Store rule: required alongside Google before submission). Same seam as
   Google: nullable `apple_sub`, `POST /api/auth/apple`, `expo-apple-authentication` button.
   Account linking (Google ↔ password) as an authenticated Settings action.
7. Data export (GDPR) — manual via support until built.
Shipped 4 Sep 2026: `measurementType` on Exercise and session-level `rpe` on Workout.

## Screens built (artboard numbers)
01 Today · 02 Live Lift · 03 Live Run · 06 Profile · 08 History · 10 Finish · 11 Summary ·
12 Share · 13/14 Exercise Detail · 16 Save/Edit activity · 17 Privacy sheet · 18–20 Onboarding ·
22 Settings. Weights are stored in kg; every display goes through `useUnits()`.
Plus login, register, exercise picker (no artboards); Plan/Feed/Rivals tabs are placeholders.

## Navigation rules learned the hard way
- Every screen reached from inside the workout modal stack must declare `presentation:
  'fullScreenModal'` and apply `useSafeAreaInsets()` itself — screens pushed above a modal inherit
  the sheet style and lose the safe-area inset. Never `router.replace('/(tabs)')` from inside
  that stack; use `router.dismissAll()`, or Today re-presents as a sheet.
- Surfaces paint edge to edge behind the status bar (the artboards' `9:41` row is the OS).

## GPS recording
`src/run/tracker.ts` registers a TaskManager background task (works on device with the Always
permission; Expo Go on iOS supports it, Android background needs a development build) and falls
back to a foreground watch. Points go into the persisted run store; pauses open a new segment so
distance never bridges a pause. Save trims the route ends per the privacy settings **before** the
POST, then sends one nested `POST /api/activities` with laps from the per-km splits. Simulator:
`xcrun simctl location <udid> start --speed=3.3 <lat,lng ...>` to drive a route.

Deep links on the simulator: `xcrun simctl openurl booted "volt://verify?token=…"` (same for
`volt://reset?token=…`); with mail disabled the token comes from
`docker compose logs app | grep "DEV ONLY"`.

## Deferred account (onboarding)
The gate lets `(onboarding)` and `workout/*` run without a token while onboarding is active.
The seeded week uses `local:<seed name>` exercise ids; Finish asks for the account at Save
(`useAuth.next = '/workout/finish'`), then resolves names against `GET /api/exercises` before
the POST. The chosen goal drives Today's race-countdown line until an Events entity exists.

## Next slices
Today low states (23–25, need Plan) → Live Activity / lock screen (development build) → social
artboards (04 Feed, 05 Rivals, 09 Friends, 21 Challenges) once the backend social phase lands →
07 Muscle map, 15 Vault when load/rating endpoints exist. See [PRODUCT.md §7](../PRODUCT.md).
