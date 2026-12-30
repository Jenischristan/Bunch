# 97: Foreground group chat notifications lose the group name

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M2`  
**Status:** needs-triage  
**Related:** 95 (config H3), 107 (config L4)

## Problem
FCM data includes sender_name, body, is_group, is_support, chat_id, message_id, but not chat_name/title (title exists only in job.title in the notification block); BunchMessagingService sets chatName from data["chat_name"].orEmpty() and buildNotification falls back to 'Bunch'.

## Evidence
- `supabase/functions/send-push/index.ts:93-101`
- `app/src/main/java/com/bunch/push/BunchMessagingService.kt:33`
- `app/src/main/java/com/bunch/push/PushNotifications.kt:99-103`

## Impact
Foreground group notifications are titled 'Bunch' instead of the group's name.

## Recommended fix
Include chat_name (and title) in the FCM data payload and pass job.title through to PushMessage.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
