# 85: isSelectedProvider indirection does not prevent row recomposition

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M9`  
**Status:** needs-triage  

## Problem
ChatScreen reads state.selectedMessageIndex directly (lines 167, 209, 365, 533) and recreates all ChatMessageRow callback lambdas on each recomposition; these unstable lambdas invalidate all visible rows despite the provider indirection.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:248-249,337-400`
- `app/src/main/java/com/bunch/ui/screens/ChatMessageRow.kt:69-98`

## Impact
Every selection change recomposes all visible message rows, causing avoidable UI work.

## Recommended fix
Hoist selection to a stable State<Int?>/MutableState read inside ChatMessageRow via derivedStateOf, and make row callbacks stable (remember with keys) passing only primitive row state.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
