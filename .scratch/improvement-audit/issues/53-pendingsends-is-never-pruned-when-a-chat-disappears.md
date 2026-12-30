# 53: pendingSends is never pruned when a chat disappears

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M11`  
**Status:** needs-triage  
**Related:** 73 (ui H9)

## Problem
projectHistory appends state.pendingSends.filter { it.chatId == chatId } only for chats present in the snapshot; drainPendingSends retries all pendingSends regardless.

## Evidence
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:252-269,339-386`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:354-384`

## Impact
If a chat is hidden/deleted while a send is queued, its PendingSend and attachment bytes remain in memory and are retried forever.

## Recommended fix
Drop or fail pending sends whose chatId is absent from a new snapshot, and evict their attachment bytes.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
