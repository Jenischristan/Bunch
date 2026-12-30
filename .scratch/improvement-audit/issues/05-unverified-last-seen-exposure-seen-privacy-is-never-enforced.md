# 05: Unverified last_seen exposure — seen_privacy is never enforced

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H4`  
**Status:** needs-triage  
**Related:** 06 (backend H5), 08 (backend H7)

## Problem
user_presence contains both is_online and last_seen; its SELECT policy gates both columns on can_view_profile_field(user_id, 'online'), whose default is 'Everyone'. private.can_view_profile_field(..., 'seen') is defined but never called by any policy, view or RPC.

## Evidence
- `supabase/migrations/20261226140000_fix_presence_receipts_and_privacy.sql:171-176`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:44`
- `supabase/migrations/20261227010000_fix_ticks_presence_devices_and_support.sql:182,193,209`

## Impact
A user with online_privacy='Everyone' and seen_privacy='Nobody' or 'My contacts' still broadcasts last_seen to every authenticated user.

## Recommended fix
Split user_presence visibility so last_seen is returned only when can_view_profile_field(user_id, 'seen') (e.g. a sanitized view with NULL masking), and remove public.user_presence from the supabase_realtime publication so Realtime cannot leak the raw column.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
