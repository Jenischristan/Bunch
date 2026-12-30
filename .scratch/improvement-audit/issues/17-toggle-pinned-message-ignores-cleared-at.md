# 17: toggle_pinned_message ignores cleared_at

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M6`  
**Status:** needs-triage  

## Problem
toggle_pinned_message checks private.is_chat_member(v_chat_id) but not private.can_access_message(p_message_id), and pinning clears pinned on all other messages in the chat for everyone.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:986-1010`

## Impact
A member who cleared a chat can pin/unpin hidden messages and affect the pin state of other participants.

## Recommended fix
Use private.can_access_message(p_message_id) (or compare m.created_at > cm.cleared_at) instead of is_chat_member.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
