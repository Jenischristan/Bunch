# 21: Missing FK-cascade indexes on deleted_messages.message_id and push_notification_jobs.(chat_id, user_id)

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M10`  
**Status:** needs-triage  
**Related:** 33 (backend L6), 10 (backend H9)

## Problem
deleted_messages PK is (user_id, message_id) with an extra index on (user_id) only; push_notification_jobs has chat_id and user_id FKs ON DELETE CASCADE with no indexes on either column.

## Evidence
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:63-70`
- `supabase/migrations/20261229000000_push_notifications.sql:106-126`

## Impact
Cascading deletes full-scan deleted_messages and push_notification_jobs for every deleted message, chat or profile, including bulk deletes in delete_my_account.

## Recommended fix
Create index deleted_messages_message_id_idx on (message_id) and indexes on push_notification_jobs(chat_id) and (user_id); drop redundant PK-prefix indexes where appropriate.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
