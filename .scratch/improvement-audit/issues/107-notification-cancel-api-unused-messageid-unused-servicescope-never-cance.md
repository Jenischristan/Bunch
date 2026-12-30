# 107: Notification cancel API unused; messageId unused; serviceScope never cancelled

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L4`  
**Status:** needs-triage  
**Related:** 95 (config H3), 97 (config M2)

## Problem
PushNotifier.cancel(chatId) is never called, so opening/reading a chat from inside the app leaves its notification in the shade. messageId is parsed but unused (notification ID is only chatId.hashCode() with no setTag/dedupe by message_id). BunchMessagingService.serviceScope has no onDestroy() cancel and onMessageReceived does binder calls on the main thread.

## Evidence
- `app/src/main/java/com/bunch/push/PushNotifications.kt:70-79,88-98`
- `app/src/main/java/com/bunch/push/BunchMessagingService.kt:11,31-39`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:27-46`

## Impact
Stale notifications remain visible after reading a chat; duplicate notifications for multiple messages in a chat; leaked service scope.

## Recommended fix
Call PushNotifierHolder.get(context).cancel(chatId) in openChatImpl/markReadImpl, move PushRuntime.snapshot and notifier.show onto serviceScope, dedupe/tag by chatId+messageId, and cancel serviceScope in onDestroy().

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
