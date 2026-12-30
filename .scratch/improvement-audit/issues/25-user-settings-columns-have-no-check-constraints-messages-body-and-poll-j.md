# 25: user_settings columns have no CHECK constraints; messages.body and poll jsonb are unbounded

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M14`  
**Status:** needs-triage  

## Problem
Arbitrary strings are accepted for photo_privacy, online_privacy, seen_privacy, about_privacy, theme_mode, etc.; any value other than 'Everyone'/'Nobody' silently falls through to the 'My contacts' branch in can_view_profile_field. messages.body has no length bound and poll is unconstrained jsonb rewritten under FOR UPDATE on every vote.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:33-53,92-107,909-984`
- `supabase/migrations/20261227010000_fix_ticks_presence_devices_and_support.sql:197-216`

## Impact
Typos or malicious writes silently alter privacy semantics; unbounded message bodies and poll JSON permit storage abuse and slow poll votes.

## Recommended fix
Add CHECK constraints for all enum-like settings columns, char_length(body) <= 4000, and pg_column_size(poll) <= 16384.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
