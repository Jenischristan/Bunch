# 06: Realtime publication leaks raw profiles.avatar_url and bio despite field-level masking

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H5`  
**Status:** needs-triage  
**Related:** 38 (data H1), 106 (config L3)

## Problem
Direct SELECT on public.profiles was revoked so clients must use visible_profiles, but profiles_select_visible remains and 20261226123500 explicitly re-adds profiles to supabase_realtime. Supabase Realtime applies RLS SELECT policies using the subscriber's JWT rather than table GRANTs, and the client subscribes to all public tables.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:451-453`
- `supabase/migrations/20261226123500_enforce_privacy_settings.sql:74-77,157-161,204-217`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:831`

## Impact
Raw avatar_url and bio reach the wire for any profile visible via can_view_profile (which includes all shared-chat members), completely bypassing photo_privacy and about_privacy.

## Recommended fix
Drop profiles_select_visible and remove public.profiles from the supabase_realtime publication; if profile-change notifications are needed, publish only a sanitized view or function output.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
