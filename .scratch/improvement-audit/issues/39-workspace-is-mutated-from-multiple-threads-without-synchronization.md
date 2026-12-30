# 39: workspace is mutated from multiple threads without synchronization

**Area:** Android data & workspace  
**Severity:** High  
**Source:** audit `data H2`  
**Status:** needs-triage  
**Related:** 76 (ui H12)

## Problem
BunchViewModel.workspace is a plain non-volatile var. dispatch does read-modify-write on Main (reconciler.reconcile(workspace, event); workspace = result.state), but presenceJob runs on Dispatchers.IO and calls refreshRemoteWorkspace() -> applyRemoteWorkspace -> dispatch directly on IO, while remoteSyncJob dispatches Realtime events on Main.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:72,249-251,390-392,426-443,462-466`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:27-46`

## Impact
Concurrent reconciliations can overwrite each other, losing incoming messages or publishing stale projections; data race on the field itself.

## Recommended fix
Funnel every dispatch through one single-threaded dispatcher (Dispatchers.Main.immediate) or a Mutex, and switch refreshRemoteWorkspace() to Main before dispatching.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
