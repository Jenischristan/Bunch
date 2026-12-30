# 50: loadSnapshot clears loadingOlderHistory, defeating the duplicate-load guard

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M8`  
**Status:** needs-triage  
**Related:** 69 (ui H5)

## Problem
chat.copy(loadingOlderHistory = false) runs on every SnapshotLoaded while BunchViewModel.loadOlderMessages relies on chat.loadingOlderHistory to prevent concurrent requests with the same cursor.

## Evidence
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:51-56`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:469-492`

## Impact
A periodic refresh completing during an older-page fetch allows a second request with the same cursor, duplicate network work and hasMoreHistory flicker.

## Recommended fix
Preserve loadingOlderHistory from state for chats with an in-flight page load, or cancel in-flight loads on snapshot.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
