# 76: Cross-thread unsynchronized access to workspace and remoteAttachmentBytes

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H12`  
**Status:** needs-triage  
**Related:** 39 (data H2)

## Problem
BunchViewModel.workspace is a plain var mutated by dispatch on Main but read directly from Dispatchers.IO in startPresenceHeartbeat and from the Realtime WebSocket thread via observeEvents { workspace.userIdToName }; remoteAttachmentBytes is likewise accessed from Main and IO.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:72,79,390,416-446,462-466`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:821-833`

## Impact
Data races and inconsistent reads on workspace and attachment bytes.

## Recommended fix
Confine all reads/writes to a single dispatcher (withContext(Dispatchers.Main.immediate) in heartbeat and Main in userIdToName provider) or protect with a Mutex/@Synchronized.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
