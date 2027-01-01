# Bunch

A cosy, Lagoon-themed Android messaging app for chats, groups, favourites and plans, with seamless light and dark modes.

Built with Kotlin, Jetpack Compose (Material 3), and a Supabase backend. The signed-in account's server state is the single source of truth for the **Workspace**; device-local storage keeps the theme, AppLock PIN, recently picked files, and a read-only snapshot of the last synced Workspace for offline viewing. There is no demo seed data.

## Features

- Direct chats, groups and a Support thread with message delivery receipts
- Attachments, polls, reactions and shared contacts
- AppLock with a device-local PIN and configurable timeout
- Eight color schemes, dynamic color, and light/dark appearance
- Presence, contacts, blocks and per-device identity
- Firebase push notifications with per-chat/per-group mute and global controls

## Quick start

1. Install [Docker](https://docs.docker.com/get-docker/), the [Supabase CLI](https://supabase.com/docs/guides/cli/getting-started), and Android Studio with JDK 17.
2. Start the local backend and apply migrations:

   ```bash
   supabase start
   supabase db reset
   ```

3. Copy `.env.example` to `.env` and fill in `SUPABASE_URL` and `SUPABASE_ANON_KEY` from `supabase status`. Use `http://10.0.2.2:54321` for an emulator, or your machine's LAN IP for a physical device.
4. Build and install the debug APK:

   ```bash
   ./gradlew assembleDebug
   ```

5. Sign up in the app with any phone number and a password — no SMS is sent on the local stack.

See [`docs/quick-start.md`](docs/quick-start.md) for details.

## Development

```bash
./gradlew testDebugUnitTest                                  # unit, Robolectric UI and Compose tests
./gradlew connectedDebugAndroidTest                          # instrumented tests
./gradlew jacocoTestReport                                   # coverage report
./gradlew assembleDebug -PbunchAppIdSuffix=.alt              # second debug app instance
```

Backend contract tests (RLS, privacy, blocking, RPCs, push outbox) run as pgTAP SQL against the local stack:

```bash
supabase test db                                             # supabase/tests/*.sql, rolled back
```

Optional end-to-end tests against a real local Supabase stack:

```bash
BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest \
  --tests 'com.bunch.data.remote.SupabaseIntegrationTest' \
  --tests 'com.bunch.data.remote.SupabasePushIntegrationTest'
```

See [`docs/guides/verification.md`](docs/guides/verification.md) for connection overrides when the stack uses a custom `SUPABASE_JWT_SECRET`.

No DI framework is used: tests swap the `WorkspaceGateway` seam for `InMemoryWorkspaceAdapter`. See [`AGENTS.md`](AGENTS.md) and [`docs/guides/verification.md`](docs/guides/verification.md).

## Documentation

- [Quick start](docs/quick-start.md)
- [Learn — domain concepts](docs/learn.md)
- [Guides](docs/guides/)
- [Reference](docs/reference.md)
- [Architecture decisions](docs/adr/)
- [Glossary](GLOSSARY.md)
- [Supabase setup overview](SUPABASE_SETUP.md)
- [Push notifications](docs/guides/push-notifications.md)
