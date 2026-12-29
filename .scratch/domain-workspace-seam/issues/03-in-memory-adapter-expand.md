# 03: Make the in-memory test adapter implement WorkspaceGateway

**What to build:** UI tests can drive the real domain seam with deterministic `WorkspaceEvent` emissions and assert on `WorkspaceCommand` submissions, without constructing Supabase Realtime actions.

**Blocked by:** 02

**Status:** ready-for-agent

- [ ] The in-memory adapter implements `WorkspaceGateway` in addition to its existing contract.
- [ ] Tests can emit typed `WorkspaceEvent`s (message insert, status update, support history, security alert) and observe submitted commands.
- [ ] Existing Realtime ViewModel test and decoder tests still pass.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
