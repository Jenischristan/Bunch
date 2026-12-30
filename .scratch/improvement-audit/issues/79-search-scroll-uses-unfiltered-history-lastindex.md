# 79: Search scroll uses unfiltered history.lastIndex

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M3`  
**Status:** needs-triage  
**Related:** 70 (ui H6), 81 (ui M5)

## Problem
LaunchedEffect(chat.id, history.size, state.chatSearchQuery) calls listState.scrollToItem(history.lastIndex) — an index into full history — while LazyColumn is populated with visibleEntries filtered by q; clamping jumps to the last match rather than the first.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:143-155,176-179`

## Impact
Entering chat search lands at an arbitrary last match instead of the first/top result.

## Recommended fix
Use visibleEntries.lastIndex (or scrollToItem(0) when entering search) and key the effect on visibleEntries.size / q explicitly.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
