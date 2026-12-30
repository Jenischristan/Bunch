# 88: Large composables combine navigation, form state, network triggers and layout with recomputed filters

**Area:** Android UI & ViewModel  
**Severity:** Architecture  
**Source:** audit `ui A2`  
**Status:** needs-triage  
**Related:** 85 (ui M9), 87 (ui A1)

## Problem
ChatScreen.kt (684), OnboardingScreen.kt (688), NewChatScreens.kt (647), ChatMessageRow.kt (598), ProfileScreen.kt (574) and MainShellScreen.kt (455) mix responsibilities; NewChatScreens.kt:240-242 calls allPeople()/isBlockedName()/usernameFor() per contact on every recomposition, and ProfileScreen.kt:85-97 recomputes all docs/links from every chat's history.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt`
- `app/src/main/java/com/bunch/ui/screens/OnboardingScreen.kt`
- `app/src/main/java/com/bunch/ui/screens/NewChatScreens.kt:240-242`
- `app/src/main/java/com/bunch/ui/screens/ProfileScreen.kt:85-97`
- `app/src/main/java/com/bunch/ui/screens/MainShellScreen.kt`

## Impact
Expensive derived calculations on every recomposition and hard-to-test screen logic.

## Recommended fix
Extract screen-level state holders and memoize allPeople/docs/links per state identity.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
