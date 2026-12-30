# 84: closeProfile() always returns to CHATS from own profile, discarding the active tab

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M8`  
**Status:** needs-triage  

## Problem
For profileChatId == null, closeProfileImpl calls selectTab(MainTab.CHATS).

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/ChatModeration.kt:171-180`
- `app/src/main/java/com/bunch/ui/viewmodel/ChatListFlows.kt:15-31`
- `app/src/main/java/com/bunch/ui/screens/ProfileScreen.kt:83`

## Impact
Opening own profile from Favourites or a settings sub-page and pressing back discards that tab.

## Recommended fix
Track the tab that opened own profile or pop a profile navigation stack instead of hardcoding MainTab.CHATS.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
