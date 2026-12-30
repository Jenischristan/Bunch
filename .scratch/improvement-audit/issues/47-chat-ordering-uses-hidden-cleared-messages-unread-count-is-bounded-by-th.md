# 47: Chat ordering uses hidden/cleared messages; unread count is bounded by the loaded page

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M5`  
**Status:** needs-triage  

## Problem
The sort key uses messagesByChat[it.id]?.lastOrNull()?.created_at without filtering hiddenMessageIds or cleared_at, and unread counts only the <=50 loaded messages.

## Evidence
- `app/src/main/java/com/bunch/data/remote/RemoteWorkspaceMapper.kt:39,122-128,146-161,188-191`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:306-312`

## Impact
A chat whose latest messages were deleted-for-me or cleared still sorts to the top; unread badges cap at 50.

## Recommended fix
Sort by the last visible message and obtain unread totals from a server-side count or chat_members aggregate.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
