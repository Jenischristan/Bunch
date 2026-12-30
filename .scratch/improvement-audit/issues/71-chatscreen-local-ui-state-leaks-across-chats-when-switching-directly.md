# 71: ChatScreen local UI state leaks across chats when switching directly

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H7`  
**Status:** needs-triage  

## Problem
highlightedMsgIdx, attachMenuOpen, activeAttachSheet and previewImage use plain remember {} not keyed on chat.id, and BunchAppRoot has no key(activeChat.id) around ChatScreen. A pending scope.launch { delay(1200); highlightedMsgIdx = null } from a pinned-bar tap can also clear the highlight in the new chat.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:111-114,271-276`
- `app/src/main/java/com/bunch/BunchAppRoot.kt:126-145`

## Impact
Push deep links, startChatWithPerson and forwardMessageTo reuse the same ChatScreen instance with stale sheet/preview state.

## Recommended fix
Key ChatScreen by activeChat.id in BunchAppRoot (or hoist/reset all local UI state on chat.id change) and cancel the highlight job when chat.id changes.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
