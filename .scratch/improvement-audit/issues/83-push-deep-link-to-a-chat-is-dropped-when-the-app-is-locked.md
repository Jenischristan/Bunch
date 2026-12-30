# 83: Push deep link to a chat is dropped when the app is locked

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M7`  
**Status:** needs-triage  

## Problem
drainPendingPushChat() returns early when s.appLockMode != null; on successful unlock, submitAppLockPinImpl sets appLockMode = null but never calls drainPendingPushChat().

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:143-150,350`
- `app/src/main/java/com/bunch/ui/viewmodel/AppLockFlows.kt:92-99`

## Impact
Tapping a push for a specific chat while locked does not open that chat unless a later refresh happens incidentally.

## Recommended fix
Call drainPendingPushChat() on successful unlock (UNLOCK / DISABLE_VERIFY).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
