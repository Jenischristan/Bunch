# 55: Client-generated created_at on sent messages can corrupt ordering

**Area:** Android data & workspace  
**Severity:** Low  
**Source:** audit `data L2`  
**Status:** needs-triage  

## Problem
sendMessage puts Instant.now().toString() into created_at even though the column defaults to now().

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:738`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:103`

## Impact
A skewed device clock produces rows out of server-time order, affecting chat sorting and (created_at, id) keyset pagination.

## Recommended fix
Omit created_at on insert and let Postgres stamp it (or use the server-returned value).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
