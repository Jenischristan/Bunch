# 07: Delete the old transport contract and finalize adapter names

**What to build:** `WorkspaceGateway` is the only server seam; the 47-method transport interface is gone, both adapters carry their final names, and the architecture docs match ADR-0001.

**Blocked by:** 05, 06

**Status:** ready-for-agent

- [ ] The 47-method transport interface is deleted; no caller references it.
- [ ] Production and in-memory adapters carry their final names; the composition root constructs the production adapter.
- [ ] Integration tests exercise the final concrete adapter directly, preserving all RLS, RPC, Realtime, Storage and Support assertions.
- [ ] `SUPABASE_SETUP.md` architecture notes match ADR-0001 and the current file layout.
- [ ] Full unit suite passes, debug APK builds, and both Bunch and Bunch 2 install cleanly on DroidLoom.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
