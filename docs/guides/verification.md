# Verification

Confirm a working setup, exercise the app against real Postgres, and catch schema regressions before they ship.

## Offline unit tests

Covers UI state, formatting, workspace mapping and every ViewModel feature, with no server needed:

```bash
./gradlew testDebugUnitTest assembleDebug
```

`BunchDataAndFormattingTest`, `RemoteWorkspaceMapperTest` and `BunchViewModelTest` (with [`InMemoryWorkspaceAdapter`](../reference.md#inmemoryworkspaceadapter)) run here.

## Integration tests against a real stack

The same suite can verify auth, RLS, RPCs, Realtime, Storage and support persistence against Postgres. Start the local stack first (see [Quick start](../quick-start.md)), then:

```bash
BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest --tests 'com.example.data.remote.SupabaseIntegrationTest'
```

`SupabaseIntegrationTest` is skipped unless `BUNCH_INTEGRATION=true` is set and a stack is running. It creates temporary real accounts and removes them at the end, so nothing it leaves behind pollutes a development database.

## Database advisories

```bash
supabase db advisors
```

Run after applying any new migration — it flags RLS and performance problems on the local stack.
