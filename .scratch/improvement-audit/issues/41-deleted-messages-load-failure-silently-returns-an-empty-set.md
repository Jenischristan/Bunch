# 41: deleted_messages load failure silently returns an empty set

**Area:** Android data & workspace  
**Severity:** High  
**Source:** audit `data H4`  
**Status:** needs-triage  

## Problem
runCatching { ... }.getOrDefault(emptySet()) treats any RLS/network error as 'nothing was deleted'. While WorkspaceReconciler.loadSnapshot unions with prior state.hiddenMessageIds, a cold start has empty state.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:288-294,335-350`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:50`
- `app/src/main/java/com/bunch/data/remote/RemoteWorkspaceMapper.kt:125-128`

## Impact
On cold start after a transient error, messages the user deleted for themselves reappear until a later successful load.

## Recommended fix
Propagate the error so syncWorkspace retries, or return an explicit partial-sync flag; never treat a failed deletion-list load as an empty list.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
