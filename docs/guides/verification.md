# Verification

Confirm a working setup, exercise the app against real Postgres, and catch schema regressions before they ship.

## Offline unit tests

Covers UI state, formatting, workspace mapping, the Compose screens and every ViewModel feature, with no server needed:

```bash
./gradlew testDebugUnitTest assembleDebug
```

`BunchDataAndFormattingTest`, `RemoteWorkspaceMapperTest` and `BunchViewModelTest` (with [`InMemoryWorkspaceAdapter`](../reference.md#inmemoryworkspaceadapter)) run here, alongside the Robolectric Compose behaviour tests:

| File | Covers |
| --- | --- |
| `ChatUiBehaviorTest` | chat list filtering, delete chat/message, export |
| `ChatComposerUiBehaviorTest` | composer send, blank guard, in-chat search |
| `OnboardingUiBehaviorTest` | every sign-up step, validation errors, login |
| `SettingsUiBehaviorTest` | settings navigation, privacy sheets, blocking, logout |
| `NewChatUiBehaviorTest` | new-chat overlay, group creation, contact search |
| `AppLockUiBehaviorTest`, `AppIconUiBehaviorTest`, `ColorSchemeUiBehaviorTest` | device-local UI state |

## Database tests (pgTAP)

The backend contract — RLS, privacy, blocking, RPCs and the push outbox — is pinned down by SQL tests in `supabase/tests/`. Each file runs inside a transaction that rolls back, so it never touches existing data:

```bash
supabase start      # the stack must be running
supabase test db
```

| File | Covers |
| --- | --- |
| `01_rls_isolation.sql` | cross-account reads/writes rejected, per-member clearing, sender-only deletes |
| `02_privacy_settings.sql` | photo/about/online/seen privacy, `visible_profiles`, `lookup_profile` masking |
| `03_blocking_privacy.sql` | asymmetric blocking, masked identity, hidden presence/messages/pushes |
| `04_chats_and_members.sql` | direct chat reuse, self chats, groups, admins, system notices |
| `05_messages_receipts_polls.sql` | delivery/read receipts, unread counts, pins, polls, tombstones |
| `06_devices_profile_account.sql` | profile edits, presence, devices and sessions, support threads, recovery, account deletion |
| `07_push_notification_queue.sql` | fan-out, mute/hidden/global/block suppression, job claiming and uniqueness |
| `08_signup_bootstrap.sql` | sign-up bootstrap, phone authority, contact linking |

A migration that changes a policy, projection or RPC must keep these green.

## Integration tests against a real stack

The Kotlin suites verify auth, RLS, RPCs, Realtime, Storage and support persistence end to end. Start the local stack first (see [Quick start](../quick-start.md)), then:

```bash
BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest \
  --tests 'com.bunch.data.remote.SupabaseIntegrationTest' \
  --tests 'com.bunch.data.remote.SupabasePushIntegrationTest'
```

Both suites are skipped unless `BUNCH_INTEGRATION=true` is set and a stack is running. They create temporary real accounts and remove them at the end, so nothing they leave behind pollutes a development database.

### Connection settings

By default the suites talk to a stock stack on `http://127.0.0.1:54321` with the demo anon key. Because `supabase/config.toml` reads `SUPABASE_JWT_SECRET` from the environment, a stack started with a custom secret needs its real keys:

```bash
eval "$(supabase status -o env | sed 's/^/export /')"
BUNCH_INTEGRATION=true \
  BUNCH_SUPABASE_URL="$API_URL" \
  BUNCH_SUPABASE_ANON_KEY="$ANON_KEY" \
  SUPABASE_SERVICE_ROLE_KEY="$SERVICE_ROLE_KEY" \
  ./gradlew :app:testDebugUnitTest \
    --tests 'com.bunch.data.remote.SupabaseIntegrationTest' \
    --tests 'com.bunch.data.remote.SupabasePushIntegrationTest'
```

## Database advisories

```bash
supabase db advisors
```

Run after applying any new migration — it flags RLS and performance problems on the local stack.
