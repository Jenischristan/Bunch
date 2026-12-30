# 69: Older-history pagination can spin in an infinite request loop

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H5`  
**Status:** needs-triage  
**Related:** 50 (data M8), 64 (ui C2)

## Problem
ChatScreen's LaunchedEffect triggers vm.loadOlderMessages(chat.id) whenever firstVisibleIndex <= 3 && hasMoreHistory && !loadingOlderHistory. The cursor comes from chat.history.firstOrNull { it.createdAt.isNotBlank() }, which never advances when OlderMessagesLoaded receives an empty page or only duplicate IDs; hasMoreHistory remains event.hasMore.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:181-189`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:469-493`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:141-153`

## Impact
loadingOlderHistory flips true -> false and re-triggers the effect with the same cursor indefinitely, hammering the server and draining battery.

## Recommended fix
Track the pagination cursor independently of history.first(), set hasMoreHistory = false when a page yields no new IDs, and add an in-flight guard plus backoff in loadOlderMessages.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
