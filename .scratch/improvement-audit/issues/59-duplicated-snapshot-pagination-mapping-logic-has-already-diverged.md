# 59: Duplicated snapshot/pagination mapping logic has already diverged

**Area:** Android data & workspace  
**Severity:** Architecture  
**Source:** audit `data A2`  
**Status:** needs-triage  

## Problem
cleared_at visibility, toChatMessage conversion, reaction attachment and date/time stamping are implemented twice in RemoteWorkspaceMapper.map() and SupabaseWorkspaceAdapter.loadOlderMessages(), with inconsistent null-timestamp handling.

## Evidence
- `app/src/main/java/com/bunch/data/remote/RemoteWorkspaceMapper.kt:122-161`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:362-404`

## Impact
Bug fixes applied to one path silently miss the other (see data M4).

## Recommended fix
Extract one MessageProjection helper (visibility predicate + DTO->domain mapping + header computation) used by both paths.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
