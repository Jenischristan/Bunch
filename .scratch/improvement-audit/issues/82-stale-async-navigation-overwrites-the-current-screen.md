# 82: Stale async navigation overwrites the current screen

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M6`  
**Status:** needs-triage  

## Problem
startChatWithPersonImpl, openSelfChatImpl, createGroupImpl and saveNewContactImpl mutate newChatRoute/currentTab inside remoteCall after a network round-trip with no check that the user is still on the originating route.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/DirectoryFlows.kt:255-260,272-277,304-324,350-385`

## Impact
Backing out during a request causes a later jump into the newly created chat or list.

## Recommended fix
Capture the originating route/nonce and apply navigation only if it still matches on completion, or use a navigation effect channel consumed by the current UI.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
