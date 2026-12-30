# 62: Test coverage gap for adapter, pagination and Realtime behavior

**Area:** Android data & workspace  
**Severity:** Architecture  
**Source:** audit `data A5`  
**Status:** needs-triage  
**Related:** 38 (data H1), 46 (data M4), 58 (data A1)

## Problem
Integration tests are opt-in behind BUNCH_INTEGRATION=true; there are no unit tests for SupabaseWorkspaceAdapter, WorkspaceCommandDispatcher, WorkspacePayloads, loadOlderMessages, hydrateAttachmentUrls or subscribeChanges. Existing unit tests cover WorkspaceReconciler, RemoteWorkspaceMapper and RealtimeWorkspaceDecoder only in isolation.

## Evidence
- `app/src/test/java/com/bunch/data/remote/SupabaseIntegrationTest.kt:99,139`
- `app/src/test/java/com/bunch/data/remote/SupabasePushIntegrationTest.kt:128`

## Impact
Adapter-level bugs (unfiltered Realtime, 20-path hydration cap, post-limit cleared_at filtering, unbounded reaction concurrency) went undetected.

## Recommended fix
Add deterministic unit tests around extracted pure helpers/fake HTTP-Realtime seams, plus an integration assertion that a user_presence heartbeat does not trigger a full syncWorkspace.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
