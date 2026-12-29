# 06: Migrate chat, message and directory flows to the gateway

**What to build:** Chat preferences, membership, sending Messages, attachments, reactions, polls, deletes, Support thread writes, Contacts and group creation all go through coarse `WorkspaceCommand` submissions.

**Blocked by:** 04

**Status:** ready-for-agent

- [ ] Chat list, message action, chat moderation and directory feature files submit domain commands through `WorkspaceGateway`, with no JSON or DTO construction in the UI tier.
- [ ] Pending sends, Tombstones, poll votes, pin exclusivity and Support thread writes behave exactly as before.
- [ ] No caller constructs `ContactDto`, `JsonObject` or `JsonElement` to talk to the server.
- [ ] All existing ViewModel and Compose UI tests pass.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
