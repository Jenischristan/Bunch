# 98: FCM token is not cleared on sign-out; notifications continue to the signed-out device

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M3`  
**Status:** needs-triage  
**Related:** 99 (config M4), 95 (config H3)

## Problem
signOut() only clears presence and local auth session; update_push_token is called only with a real token, never with "", leaving user_devices.fcm_token populated so push_recipients_for_message keeps queueing private messages to that install.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/AuthFlows.kt:367-379`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:204-216`
- `app/src/main/java/com/bunch/push/PushTokenRegistrar.kt:48-60`
- `supabase/migrations/20261229000000_push_notifications.sql:97-99`

## Impact
After logout or device handoff, private message pushes continue to the signed-out installation.

## Recommended fix
Before client.auth.signOut(), call update_push_token(deviceKey, "") (or a dedicated clear_push_token RPC) and clear PushRuntime / FirebaseMessaging.deleteToken() as appropriate; add an integration test asserting the token is cleared.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
