# 35: private.* RLS helper functions are GRANTed EXECUTE to authenticated

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L8`  
**Status:** needs-triage  

## Problem
Authorization helpers in the private schema (can_view_profile, can_view_profile_field, etc.) are executable by authenticated users, despite USAGE on private being revoked from public/anon/authenticated in init:7-9 (re-granted later).

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1188-1193`
- `supabase/migrations/20261226123500_enforce_privacy_settings.sql:69-72`
- `supabase/migrations/20261227010000_fix_ticks_presence_devices_and_support.sql:220-221`

## Impact
Any client can call e.g. private.can_view_profile(uuid) or can_view_profile_field(uuid, text) as a boolean oracle for contact/chat relationships and privacy settings.

## Recommended fix
Revoke EXECUTE on private.* from authenticated/anon/public so only RLS policies (SECURITY DEFINER/INVOKER contexts) can use them; verify no client RPC depends on them.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
