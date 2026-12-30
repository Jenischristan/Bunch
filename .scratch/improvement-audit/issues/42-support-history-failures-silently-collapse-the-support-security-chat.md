# 42: Support-history failures silently collapse the support/security chat

**Area:** Android data & workspace  
**Severity:** High  
**Source:** audit `data H5`  
**Status:** needs-triage  
**Related:** 41 (data H4)

## Problem
syncWorkspace catches all non-cancellation exceptions from loadSupportHistory() and returns emptyList(); WorkspaceReconciler.supportHistoryLoaded deletes the support chat when visible.isEmpty() && !activeChanged.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:84-96`
- `app/src/main/java/com/bunch/workspace/WorkspaceReconciler.kt:213-250`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:294-297,504-514`

## Impact
A transient support-history error hides the 'Bunch' chat and any new_device_login security alerts.

## Recommended fix
Propagate the failure (or make supportHistory nullable and skip SupportHistoryLoaded on failure) so the last known support chat remains visible.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
