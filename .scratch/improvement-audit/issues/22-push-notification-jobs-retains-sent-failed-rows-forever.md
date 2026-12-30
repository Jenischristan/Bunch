# 22: push_notification_jobs retains sent/failed rows forever

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M11`  
**Status:** needs-triage  

## Problem
There is no cleanup policy for status in ('sent','failed') and no index on (status, created_at) to support a retention sweep.

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:106-129`

## Impact
The outbox grows unboundedly at one row per message x recipient device.

## Recommended fix
Add a scheduled pg_cron/pg_net cleanup with 7-30 day retention and an index on (status, created_at).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
