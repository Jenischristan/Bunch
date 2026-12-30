# 60: Workspace state leaks past the seam and is mutated outside the reconciler

**Area:** Android data & workspace  
**Severity:** Architecture  
**Source:** audit `data A3`  
**Status:** needs-triage  
**Related:** 65 (ui H1), 52 (data M10)

## Problem
BunchUiState omits nameToUserId, userIdToName, deviceKeys and chatDirectOtherId, so UI flow files read vm.workspace directly; toggleMuteImpl assigns workspace = workspace.copy(...) directly, bypassing dispatch/WorkspaceReconciler.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/ChatModeration.kt:139-149,209,218,282`
- `app/src/main/java/com/bunch/ui/viewmodel/SettingsFlows.kt:133`
- `app/src/main/java/com/bunch/ui/viewmodel/DirectoryFlows.kt:249-250,299,358`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:285,290`
- `app/src/main/java/com/bunch/workspace/WorkspaceState.kt:23-48`

## Impact
Two sources of truth for Workspace mutations; reconciler invariants and effects can be skipped.

## Recommended fix
Expose needed ID maps in BunchUiState (or domain query methods on the ViewModel) and route every mutation through a WorkspaceEvent.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
