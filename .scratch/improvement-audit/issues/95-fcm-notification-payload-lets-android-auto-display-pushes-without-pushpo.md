# 95: FCM notification payload lets Android auto-display pushes without PushPolicy, bypassing client mute/state checks

**Area:** Build, push, config & tooling  
**Severity:** High  
**Source:** audit `config H3`  
**Status:** needs-triage  
**Related:** 97 (config M2), 107 (config L4), 02 (backend H1)

## Problem
send-push sends both notification: { title, body } and data: {...}. When the app is background/killed, FCM displays the notification itself and BunchMessagingService.onMessageReceived is not called, so PushPolicy.shouldNotify (active chat, local notificationsEnabled, mutedChatIds, systemNotificationsEnabled) and AndroidPushNotifier.buildNotification (per-chat ID collapse, deep-link intent, BigTextStyle) are skipped. Server-side mute filtering happens at enqueue time only.

## Evidence
- `supabase/functions/send-push/index.ts:89-111`
- `app/src/main/java/com/bunch/push/BunchMessagingService.kt:28-51`
- `app/src/main/java/com/bunch/push/PushNotifications.kt:32-45`

## Impact
Pushes appear despite state changes between enqueue and delivery (mute/unmute, sign-out, global switch), with no deep-link intent or BigTextStyle and divergent titles.

## Recommended fix
Send data-only FCM messages (remove the notification object; put title and chat_name in data) so onMessageReceived always runs and PushPolicy is the single decision point. Set android.collapse_key / notification tag = chatId so messages in a chat do not stack.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
