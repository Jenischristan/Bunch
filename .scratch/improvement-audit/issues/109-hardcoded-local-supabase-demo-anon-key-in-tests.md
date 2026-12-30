# 109: Hardcoded local Supabase demo anon key in tests

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L6`  
**Status:** needs-triage  

## Problem
Both integration tests default to the well-known local-Supabase demo anon JWT instead of reading it from the environment or CLI. Not a production secret, but breaks against non-default local setups.

## Evidence
- `app/src/test/java/com/bunch/data/remote/SupabasePushIntegrationTest.kt:39`
- `app/src/test/java/com/bunch/data/remote/SupabaseIntegrationTest.kt:45`

## Impact
Integration tests fail on local stacks with custom anon keys.

## Recommended fix
Read bunch.anon system property or supabase status -o env, as serviceRoleKey() already does at SupabasePushIntegrationTest.kt:41-48.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
