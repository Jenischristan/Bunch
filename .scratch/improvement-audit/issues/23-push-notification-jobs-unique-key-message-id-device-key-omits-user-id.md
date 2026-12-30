# 23: push_notification_jobs unique key (message_id, device_key) omits user_id

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M12`  
**Status:** needs-triage  

## Problem
user_devices uniqueness is (user_id, device_key), but the outbox uniqueness and ON CONFLICT target use only (message_id, device_key).

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:123,215`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:146`

## Impact
If two users' devices ever share a client-generated device_key, ON CONFLICT DO NOTHING silently drops one recipient's push.

## Recommended fix
Change to unique (message_id, user_id, device_key) and include user_id in the conflict target.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
