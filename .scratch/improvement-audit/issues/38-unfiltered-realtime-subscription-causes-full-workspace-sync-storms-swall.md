# 38: Unfiltered Realtime subscription causes full-workspace sync storms, swallows connection failures and has no reconnect replay

**Area:** Android data & workspace  
**Severity:** High  
**Source:** audit `data H1`  
**Status:** needs-triage  
**Related:** 06 (backend H5), 51 (data M9), 10 (backend H9)

## Problem
subscribeChanges registers postgresChangeFlow<PostgresAction>(schema = "public") {} with no table or event filter. RealtimeWorkspaceDecoder.decode returns null for all non-MessageDto/non-new_device_login actions, mapped to RefreshRequested -> syncWorkspace (~10 queries + N message-page queries). Each client's 15s update_presence heartbeat writes user_presence, so every other client reloads its entire workspace every 15 seconds. connect()/subscribe() failures are swallowed with runCatching and removeChannel removes all subscriptions globally.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:98-106,820-839`
- `app/src/main/java/com/bunch/data/remote/RealtimeWorkspaceDecoder.kt:12-22`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:416-446`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1333`

## Impact
Severe unnecessary backend load, battery drain and UI refresh flicker proportional to the number of online devices; events missed during a disconnect are never replayed when the app is idle.

## Recommended fix
Use table-scoped PostgresChangeFilter for messages/support_messages and relevant tables, ignore user_presence updates instead of RefreshRequested, observe Realtime/channel status to retry connect/subscribe and emit one RefreshRequested on reconnect, and remove only this adapter's own channel on cancellation.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: Table-scoped Realtime subscriptions via WorkspaceRealtimeRouter (excludes user_presence, profiles, user_devices), debounced refresh coalescing, retry with backoff and reconnect replay. Verified with WorkspaceRealtimeRouterTest and local Supabase integration test.
