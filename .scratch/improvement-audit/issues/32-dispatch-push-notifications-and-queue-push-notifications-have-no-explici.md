# 32: dispatch_push_notifications and queue_push_notifications have no explicit REVOKE

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L5`  
**Status:** needs-triage  

## Problem
Both trigger-returning functions are created without explicit revoke from PUBLIC, leaving default PUBLIC EXECUTE (mitigated only because trigger-returning functions cannot be called directly as RPCs).

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1175-1186`
- `supabase/migrations/20261229000000_push_notifications.sql:199-200,228-255`

## Impact
Inconsistent with the project's explicit ACL convention for all other functions.

## Recommended fix
Add explicit revoke all on function ... from public, anon, authenticated to match the rest of the schema.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
