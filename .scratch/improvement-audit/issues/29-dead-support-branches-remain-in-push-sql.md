# 29: Dead 'support' branches remain in push SQL

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L2`  
**Status:** needs-triage  

## Problem
20261226130000 restricts chats.kind to ('direct','group'), yet 20261229000000 still branches on c.kind = 'support' and push_notification_jobs.is_support is always false.

## Evidence
- `supabase/migrations/20261226130000_remove_demo_data_and_wire_support.sql:135`
- `supabase/migrations/20261229000000_push_notifications.sql:158,172,117`

## Impact
Dead code and a misleading is_support flag in the push outbox.

## Recommended fix
Remove the unreachable support branches and drop or repurpose is_support if the Support thread no longer participates in push dispatch.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
