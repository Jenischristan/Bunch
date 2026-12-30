# 26: max_rows = 1000 silently truncates unbounded workspace reads

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M15`  
**Status:** needs-triage  
**Related:** 11 (backend H10)

## Problem
The client pages chat messages around PostgREST's max_rows = 1000, but visible_profiles.select(), chat_members.select(), contacts.select(), user_presence.select() and user_devices.select() are unpaginated.

## Evidence
- `supabase/config.toml:18`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:277-287`

## Impact
Past 1000 rows, contacts, profiles, members, presence and devices are silently missing from the Workspace.

## Recommended fix
Add server-side range pagination or incremental sync (updated_at cursor) for these tables; consider raising max_rows only with matching explicit query limits.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
