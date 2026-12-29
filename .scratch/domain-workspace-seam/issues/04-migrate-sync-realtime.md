# 04: Migrate Workspace sync, Realtime and receipts to the gateway

**What to build:** Sign-in, refresh and Realtime message delivery flow through the domain seam; no Supabase action type or DTO reaches the ViewModel, and receipts plus security-alert toasts work as before.

**Blocked by:** 03

**Status:** ready-for-agent

- [ ] The ViewModel sync, session and Realtime entry points depend on `WorkspaceGateway` rather than the transport contract.
- [ ] Realtime fast-path messages, status updates, read/delivered receipts and security alerts all work through typed `WorkspaceEvent`s.
- [ ] Device-local Theme override is still applied during every Workspace sync.
- [ ] Realtime wiring is tested by emitting `WorkspaceEvent`s through the in-memory adapter, with no full Workspace reload on the fast path.
- [ ] All unit tests pass and the debug APK builds.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
