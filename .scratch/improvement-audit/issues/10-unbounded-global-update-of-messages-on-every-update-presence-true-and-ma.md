# 10: Unbounded global UPDATE of messages on every update_presence(true) and mark_all_chats_read

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H9`  
**Status:** needs-triage  
**Related:** 21 (backend M10), 38 (data H1)

## Problem
update_presence runs on every app foreground/resume and updates every 'sent' message from other senders across all of the user's chats to 'delivered'; mark_all_chats_read similarly updates every non-'read' message with no created_at or last_read_at bound.

## Evidence
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:253-267`
- `supabase/migrations/20261226140000_fix_presence_receipts_and_privacy.sql:108-118,143-156`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:422,437`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:42`

## Impact
O(total messages) scan and write amplification on every foreground event, causing lock contention and WAL bloat as history grows.

## Recommended fix
Bound updates by m.created_at <= coalesce(cm.last_read_at, now()), scope mark_chat_read to the specific chat, add an index on (chat_id, status, created_at), and move global receipt sweeps to a background job.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
