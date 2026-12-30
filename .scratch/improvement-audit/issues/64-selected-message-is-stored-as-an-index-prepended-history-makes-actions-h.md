# 64: Selected message is stored as an index; prepended history makes actions hit the wrong message

**Area:** Android UI & ViewModel  
**Severity:** Critical  
**Source:** audit `ui C2`  
**Status:** needs-triage  
**Related:** 69 (ui H5), 50 (data M8)

## Problem
selectedMessageIndex: Int? indexes chat.history. olderMessagesLoaded prepends messages (combined = prepended + existing), shifting all indices, but nothing remaps the selection. ChatTopBar, ChatMessageRow and MessageActions all use the stale index.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchUiState.kt:92`
- `app/src/main/java/com/bunch/ui/screens/ChatTopBar.kt:54-55,162-196`
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:344-399`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:100-104,110-137,139-175,183-255,307-340`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:155-158`

## Impact
Long-press message X, scroll to top to load older history, then tap react/delete/pin/forward -> acts on a different message, potentially deleting or pinning the wrong one.

## Recommended fix
Store selectedMessageId: String? and resolve history.indexOfFirst { it.id == id } at every read/write site; or remap the index whenever history is replaced/prepended and clear selection on chat switch/truncation.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: Selection stored as selectedMessageId with computed selectedMessageIndex; pin/delete resolve by ID. Verified with BunchViewModelTest.
