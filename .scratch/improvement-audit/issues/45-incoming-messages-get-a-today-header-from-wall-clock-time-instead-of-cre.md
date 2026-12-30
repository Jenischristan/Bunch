# 45: Incoming messages get a 'Today' header from wall-clock time instead of created_at

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M3`  
**Status:** needs-triage  

## Problem
val today = formatDateHeader(now, now) is always 'Today', and incoming messages are appended with dateHeader = today regardless of event.message.createdAt; appended order also ignores timestamp. olderMessagesLoaded already uses recomputeDateHeaders based on parseIsoTimestamp(m.createdAt), so the two paths disagree.

## Evidence
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:89-122,173-189`

## Impact
Delayed or backfilled messages from a previous day appear under 'Today' and can be appended out of order.

## Recommended fix
Derive the header from parseIsoTimestamp(event.message.createdAt) relative to the previous message's day, insert in (created_at, id) order, and reuse recomputeDateHeaders.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
