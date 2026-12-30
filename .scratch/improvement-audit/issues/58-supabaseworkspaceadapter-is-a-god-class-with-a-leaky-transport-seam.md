# 58: SupabaseWorkspaceAdapter is a god class with a leaky transport seam

**Area:** Android data & workspace  
**Severity:** Architecture  
**Source:** audit `data A1`  
**Status:** needs-triage  
**Related:** 48 (data M6), 62 (data A5)

## Problem
One 844-line class (~60 suspend funs) owns Auth, PostgREST RPCs, Storage uploads/signed URLs, Realtime subscription management, row mapping, pagination and hydration. WorkspaceCommandDispatcher is a large when delegating to it, and rawClient() exposes SupabaseClient used by SupabasePushIntegrationTest.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:74-844`
- `app/src/main/java/com/bunch/data/remote/WorkspaceCommandDispatcher.kt:9-143`
- `app/src/test/java/com/bunch/data/remote/SupabasePushIntegrationTest.kt:143-154`

## Impact
ADR-0001's seam is weakened: transport details are concentrated in an unmaintainable class and the raw client escapes into callers.

## Recommended fix
Split into SupabaseAuthApi, SupabasePostgrestApi, SupabaseStorageApi and SupabaseRealtimeSource composed by a thin SupabaseWorkspaceAdapter : WorkspaceGateway; keep rawClient() test-only or remove it.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
