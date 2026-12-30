# 43: Tombstone reinsertion can move an old deleted message to the bottom of the chat

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M1`  
**Status:** needs-triage  

## Problem
loadSnapshot passes the freshly fetched newest page (<=50 messages) as serverHistory while projectHistory reads localHistory from prior state (which may include older pages). For each tombstone missing from serverIds, insertAt defaults to result.size and only neighbors found in result can reposition it.

## Evidence
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:339-386,51-56`

## Impact
A tombstoned message from an older page is appended as the newest message, and deriveSummary makes DELETED_MESSAGE_TEXT the chat preview.

## Recommended fix
Only reinsert tombstones whose neighbor exists in result, or place by createdAt relative to result boundaries; drop tombstones older than the loaded page.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
