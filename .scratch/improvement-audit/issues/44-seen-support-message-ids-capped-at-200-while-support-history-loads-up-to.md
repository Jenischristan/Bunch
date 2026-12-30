# 44: Seen support-message IDs capped at 200 while support history loads up to 1000

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M2`  
**Status:** needs-triage  

## Problem
saveSeenSupportMessageIds persists ids.toList().takeLast(200), but loadSupportMessages fetches up to 1000 rows and every SupportHistoryLoaded adds all history IDs to seen and saves them.

## Evidence
- `app/src/main/java/com/bunch/data/BunchData.kt:275-279`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:470-484`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:217-219`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:72,252-254`

## Impact
After >200 support messages, cold starts reload seenSupportMessageIds with oldest IDs missing, so fresh re-includes old alerts -> duplicate 'New sign-in detected' toasts and inflated unread counts on every restart.

## Recommended fix
Persist a high-water mark (last seen created_at/id) or raise the cap to cover the full support history and prune history consistently.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
