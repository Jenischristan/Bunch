# 70: ChatScreen yanks the user to the bottom on every history size change

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H6`  
**Status:** needs-triage  
**Related:** 79 (ui M3), 85 (ui M9)

## Problem
LaunchedEffect(chat.id, history.size, state.chatSearchQuery) unconditionally calls listState.scrollToItem(history.lastIndex) whenever anchor == null && selectedMessageIndex == null.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:137-155`

## Impact
Any incoming message or remote refresh that changes message count while the user is reading older history forcibly resets the viewport to the bottom.

## Recommended fix
Only auto-scroll when already near the bottom (e.g. visibleItemsInfo.lastOrNull()?.index >= history.lastIndex - 3), tracked with derivedStateOf.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
