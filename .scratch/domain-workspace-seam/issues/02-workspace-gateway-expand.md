# 02: Add WorkspaceGateway and SupabaseWorkspaceAdapter beside the old contract

**What to build:** The domain seam and production adapter exist and work end-to-end against Supabase, while the existing transport contract stays in place so every existing caller and test remains green.

**Blocked by:** 01

**Status:** ready-for-agent

- [ ] `WorkspaceGateway` in the Workspace module exposes session bootstrap/validation, synchronous Workspace sync, command submission and a typed `Flow<WorkspaceEvent>`.
- [ ] `WorkspaceCommand` is a sealed hierarchy grouped by domain concept, with coarse domain fields and no RPC, JSON or DTO types.
- [ ] `SupabaseWorkspaceAdapter` implements the gateway by delegating to the existing transport implementation; all RPC names, DTOs, JSON column maps and Realtime `PostgresAction` decoding stay behind the seam.
- [ ] No transport types cross the new seam; `PostgresAction` is never exposed by the gateway.
- [ ] All existing unit tests pass and the debug APK builds.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
