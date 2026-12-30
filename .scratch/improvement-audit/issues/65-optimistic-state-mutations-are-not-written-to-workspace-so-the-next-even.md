# 65: Optimistic _state mutations are not written to workspace, so the next event reverts them

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H1`  
**Status:** needs-triage  
**Related:** 60 (data A3), 87 (ui A1)

## Problem
dispatch() sets workspace = result.state and then unconditionally copies w.chats into _state for every event. Only toggleMuteImpl updates workspace alongside _state. All optimistic pin/favourite/block/reaction/poll-vote/delete/mark-all-read/unread updates write only _state.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:249-276`
- `app/src/main/java/com/bunch/ui/viewmodel/ChatModeration.kt:142-148`
- `app/src/main/java/com/bunch/ui/viewmodel/ChatListFlows.kt:80-90,100-124,126-142,177-187,192-200`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:90-98,110-137,157-162,336-338,416-424`
- `app/src/main/java/com/bunch/ui/viewmodel/SettingsFlows.kt:130-132,141-150,168-177`

## Impact
Any IncomingMessage, LocalMessageSent, receipt or 400ms-debounced refresh silently restores stale workspace.chats until the server snapshot arrives, creating visible UI flicker/reversion.

## Recommended fix
Route all chat mutations through dispatch(...)/WorkspaceEvent, or provide a single mutateWorkspace helper that updates both workspace and _state atomically as toggleMuteImpl does. Never mutate _state.chats directly.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: updateUiState single writer keeps workspace projection in sync with optimistic UI mutations, and dispatch is serialized under a state lock. Verified with BunchViewModelTest.
