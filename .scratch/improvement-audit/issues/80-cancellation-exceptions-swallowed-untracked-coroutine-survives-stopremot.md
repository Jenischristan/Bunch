# 80: Cancellation exceptions swallowed; untracked coroutine survives stopRemoteSync

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M4`  
**Status:** needs-triage  

## Problem
startPresenceHeartbeat launches an immediate viewModelScope.launch never assigned to presenceJob, so stopRemoteSync cannot cancel it. refreshRemoteWorkspace and remoteCall catch Exception including CancellationException (remoteCall even shows a toast and schedules a refresh on cancellation); finishSplash's outer catch also catches cancellation.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:213,420-425,448-460,504-514,526-544`

## Impact
Leaked coroutine and spurious error toasts/refresh loops during sign-out or scope cancellation.

## Recommended fix
Always catch CancellationException first and rethrow; assign or supervise the initial heartbeat launch under presenceJob.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
