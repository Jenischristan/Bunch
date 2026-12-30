# 108: Docs/code drift across five files

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L5`  
**Status:** needs-triage  
**Related:** 28 (backend L1)

## Problem
docs/reference.md:66-74 omits 20261229000000_push_notifications.sql; docs/testing-analysis.md:77 claims no JaCoCo (false per app/build.gradle.kts:8,102-128 and README.md:42) and :35,45,62,78 claims androidTest only has ExampleInstrumentedTest (actually MessageStatusIconInstrumentedTest.kt has 4 tests); docs/guides/push-notifications.md:8 says BunchMessagingService fetches the token on sign-in (actually BunchViewModel.finishAuthImpl -> PushRegistrarHolder.refresh at AuthFlows.kt:337); docs/guides/verification.md:15-23 omits SupabasePushIntegrationTest; metadata.json:4-5 has empty requestFramePermissions/majorCapabilities despite POST_NOTIFICATIONS and messaging/push.

## Evidence
- `docs/reference.md:66-74`
- `docs/testing-analysis.md:35,45,62,77,78`
- `docs/guides/push-notifications.md:8`
- `docs/guides/verification.md:15-23`
- `metadata.json:4-5`

## Impact
Documentation misleads contributors and misstates test/coverage/tooling state.

## Recommended fix
Update all five files to match the current code; add a docs-check step or generate the migration table from supabase/migrations/.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
