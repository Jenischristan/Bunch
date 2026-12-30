# 11: visible_profiles_for_me() scans the entire profiles table with per-row SECURITY DEFINER calls

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H10`  
**Status:** needs-triage  
**Related:** 26 (backend M15)

## Problem
visible_profiles is a security_invoker view over public.profiles with WHERE private.can_view_profile(p.id) plus private.can_view_bio(p.id) and private.can_view_avatar(p.id) in the SELECT list — 5 correlated subqueries per row. loadWorkspace calls visible_profiles.select() with no filter, capped silently at max_rows = 1000.

## Evidence
- `supabase/migrations/20261226123500_enforce_privacy_settings.sql:119-158`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:277`

## Impact
Directory/sync cost grows linearly with total profiles, callers cannot push down predicates through the definer function, and profiles beyond 1000 are silently missing.

## Recommended fix
Implement visible_profiles as a regular security_invoker view with RLS policies enforcing field masking via column grants/policies, or add an indexed profile_visibility cache and avoid 3x definer helper calls per row. Add pagination for large directories.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
