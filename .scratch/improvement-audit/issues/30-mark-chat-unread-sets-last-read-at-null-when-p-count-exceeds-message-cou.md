# 30: mark_chat_unread sets last_read_at = NULL when p_count exceeds message count

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L3`  
**Status:** needs-triage  

## Problem
When the subquery computing the new last_read_at returns no rows (p_count > number of messages), the RPC sets last_read_at = NULL, marking every message unread instead of clamping to the oldest message.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:860-883`

## Impact
Marking e.g. 5 messages unread in a 2-message chat marks the entire chat unread.

## Recommended fix
Clamp to the oldest message's created_at (or a minimum timestamp) instead of NULL when p_count exceeds the chat's history.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
