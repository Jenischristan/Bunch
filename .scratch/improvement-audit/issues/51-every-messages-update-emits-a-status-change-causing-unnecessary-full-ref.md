# 51: Every messages UPDATE emits a status change, causing unnecessary full refreshes

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M9`  
**Status:** needs-triage  

## Problem
decodeUpdate decodes any messages UPDATE and statusFromRemote returns SENT for 'sent', so poll votes, edits or updates to unloaded messages are emitted as MessageStatusChanged; messageStatusChanged returns WorkspaceEffect.RefreshWorkspace when the message is not in loaded history.

## Evidence
- `app/src/main/java/com/bunch/data/remote/RealtimeWorkspaceDecoder.kt:52-56`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:191-211`

## Impact
Full workspace reloads triggered by unrelated message updates or reactions, compounding the Realtime storm.

## Recommended fix
Inspect PostgresAction.Update.columns (or old_record diff) and emit only when status/pinned actually changed; ignore updates to unloaded messages.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
