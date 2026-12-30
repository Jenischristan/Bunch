# 20: delete_my_account purges the user's messages for all participants and deletes unrelated empty chats

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M9`  
**Status:** needs-triage  

## Problem
The RPC deletes all messages where sender_id = v_me, then deletes chat_members for v_me, then deletes every empty chat in the table — not just chats the caller belonged to. This contradicts messages.sender_id ON DELETE SET NULL.

## Evidence
- `supabase/migrations/20261226130000_remove_demo_data_and_wire_support.sql:193-212`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:95`

## Impact
Deleting one account erases group history for other users and can delete unrelated empty chats.

## Recommended fix
Decide explicitly between GDPR-style erasure and history preservation (if preserving, rely on ON DELETE SET NULL and scrub body/file/poll), and scope chat deletion to c.id in (select chat_id from chat_members where user_id = v_me).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
