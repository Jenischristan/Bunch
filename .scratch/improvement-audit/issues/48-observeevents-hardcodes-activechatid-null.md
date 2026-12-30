# 48: observeEvents hardcodes activeChatId = null

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M6`  
**Status:** needs-triage  

## Problem
RealtimeWorkspaceDecoder.decode(action, null, ...) always produces IncomingMessage(activeChatId = null); BunchViewModel.handleWorkspaceEvent patches it with event.copy(activeChatId = _state.value.activeChatId).

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:98-105`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:462-466`
- `app/src/main/java/com/bunch/workspace/WorkspaceGateway.kt`

## Impact
The WorkspaceGateway.observeEvents contract is violated for any other consumer: incoming messages in the open chat would increment unread and emit MarkDelivered receipts.

## Recommended fix
Accept activeChatId: () -> String? in observeEvents, or remove activeChatId from IncomingMessage and let the caller resolve it.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
