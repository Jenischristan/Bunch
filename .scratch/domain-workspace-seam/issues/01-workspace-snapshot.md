# 01: Move WorkspaceSnapshot into the Workspace module

**What to build:** The Workspace owns its signed-in-account snapshot type, so the Workspace reconciliation module has no dependency on the remote transport package, and all existing Workspace sync and tests behave exactly as before.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

- [ ] `WorkspaceSnapshot` lives in the Workspace module with the same fields as the current server projection.
- [ ] `WorkspaceEvent.SnapshotLoaded` carries `WorkspaceSnapshot`; the remote mapping module produces it.
- [ ] A compatibility alias keeps unmigrated callers compiling until the contract step.
- [ ] All existing unit tests pass and the debug APK builds.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
