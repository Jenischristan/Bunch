# 99: Token rotation failures silently drop the FCM token

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M4`  
**Status:** needs-triage  

## Problem
SupabasePushTokenRegistrar.register() returns early when SupabaseClientProvider.client == null or auth.currentUserOrNull() == null, and onNewToken / PushRegistrarHolder.refresh swallow all exceptions with runCatching. If FCM rotates while signed out or during init, the new token is lost until next sign-in.

## Evidence
- `app/src/main/java/com/bunch/push/PushTokenRegistrar.kt:48-79`
- `app/src/main/java/com/bunch/push/BunchMessagingService.kt:21-26`
- `app/src/main/java/com/bunch/ui/viewmodel/AuthFlows.kt:337`

## Impact
Intermittent push delivery failure after token rotation with no retry.

## Recommended fix
Persist a pending token in BunchLocalStore and flush it on auth session restoration; retry RPC failures with backoff/WorkManager; add an integration test for onNewToken updating user_devices.fcm_token.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
