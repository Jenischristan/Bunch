# 05: Migrate authentication, profile and settings flows to the gateway

**What to build:** Sign-up, login, recovery, password/phone changes, account deletion, profile edits, settings, blocked names, devices and AppLock-related server calls go through coarse `WorkspaceCommand` submissions.

**Blocked by:** 04

**Status:** ready-for-agent

- [ ] Auth, profile, settings and AppLock feature files submit domain commands through `WorkspaceGateway`, with no JSON or DTO construction in the UI tier.
- [ ] Settings queries (phone registered, username available, profile lookup) return domain results rather than transport DTOs.
- [ ] Theme and AppLock remain device-local; remote appearance values never overwrite them.
- [ ] All existing ViewModel and Compose UI tests pass.

Completed: implemented and verified with `./gradlew testDebugUnitTest assembleDebug --offline` (51 tests pass); both DroidLoom variants installed.
