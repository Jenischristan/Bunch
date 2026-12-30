# 46: Pagination applies cleared_at after limit and reports hasMore from hidden rows

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M4`  
**Status:** needs-triage  
**Related:** 59 (data A2)

## Problem
loadOlderMessages uses limit(pageSize + 1L) and hasMore = rows.size > pageSize on all rows, then filters out cleared messages; a page of cleared-only messages returns MessagePage(emptyList(), hasMore = true), forcing repeated empty loads. Rows with null timestamp are kept by loadOlderMessages but hidden by RemoteWorkspaceMapper.map.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:354-405`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:135-171`
- `app/src/main/java/com/bunch/data/remote/RemoteWorkspaceMapper.kt:122-128`

## Impact
Infinite empty pagination requests and inconsistent visibility for malformed timestamps.

## Recommended fix
Push created_at > clearedAt into the PostgREST filter, compute hasMore on the visible result, and unify null-timestamp handling in one shared visibility predicate.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
