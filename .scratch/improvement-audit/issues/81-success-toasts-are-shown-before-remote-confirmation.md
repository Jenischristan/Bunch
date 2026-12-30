# 81: Success toasts are shown before remote confirmation

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M5`  
**Status:** needs-triage  
**Related:** 82 (ui M6)

## Problem
askReportImpl and addPersonToGroupImpl call showToast after remoteCall(...) returns immediately (it launches a coroutine); saveEditGroupImpl and saveEditMeImpl show 'Group saved'/'Profile saved' unconditionally even if submit fails.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/ChatModeration.kt:111-116,287-288`
- `app/src/main/java/com/bunch/ui/viewmodel/ChatListFlows.kt:80-91`
- `app/src/main/java/com/bunch/ui/viewmodel/DirectoryFlows.kt:110-111,196-197`

## Impact
False success feedback when the network call fails.

## Recommended fix
Show success feedback from inside the coroutine after submit succeeds, or move showToast into the remoteCall success block.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
