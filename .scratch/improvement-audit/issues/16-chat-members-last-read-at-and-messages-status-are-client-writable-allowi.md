# 16: chat_members.last_read_at and messages.status are client-writable, allowing forged read receipts

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M5`  
**Status:** needs-triage  

## Problem
Clients hold column-level UPDATE on chat_members.last_read_at and messages.status with only ownership/membership checks. A sender can mark their own message 'read' (bypassing the recipient's receipts setting), or a recipient can set last_read_at to a future timestamp to mark all of a sender's messages read via mark_chat_read.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:599-600,603,494-497`
- `supabase/migrations/20261226140000_fix_presence_receipts_and_privacy.sql:113-118`

## Impact
Delivery receipts cannot be trusted; privacy setting receipts is bypassable.

## Recommended fix
Revoke direct UPDATE on last_read_at and status; route all receipt mutations through mark_chat_read / mark_chat_delivered / mark_all_chats_read, and validate last_read_at <= now() if it stays writable.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
