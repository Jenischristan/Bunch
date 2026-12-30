# 101: No CI at all — no build, test, lint or release gate

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M6`  
**Status:** needs-triage  
**Related:** 96 (config M1), 102 (config M7), 92 (config H2a)

## Problem
No .github/workflows/, .gitlab-ci.yml or other pipeline exists; ./gradlew lint currently fails (config H2a/b/c) and release signing relies on undocumented local env vars.

## Evidence
- `(repository root — no CI configuration)`
- `app/build/reports/lint-results-debug.txt:620`

## Impact
Regressions and lint errors reach the main branch unnoticed; no reproducible release process.

## Recommended fix
Add a CI workflow running ./gradlew lint testDebugUnitTest assembleDebug, a release R8 smoke build with a dummy keystore plus mapping artifact, and an optional BUNCH_INTEGRATION=true job with supabase start.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
