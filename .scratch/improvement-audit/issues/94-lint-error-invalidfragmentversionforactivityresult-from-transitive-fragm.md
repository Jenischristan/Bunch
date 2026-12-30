# 94: Lint error: InvalidFragmentVersionForActivityResult from transitive fragment:1.1.0

**Area:** Build, push, config & tooling  
**Severity:** High  
**Source:** audit `config H2c`  
**Status:** needs-triage  

## Problem
play-services-basement:18.10.0 pulls androidx.fragment:fragment:1.1.0; although MainActivity extends ComponentActivity (so no runtime issue), androidx.activity's lint check fails on registerForActivityResult.

## Evidence
- `app/src/main/java/com/bunch/MainActivity.kt:56`
- `app/build/reports/lint-results-debug.txt:88-103`

## Impact
lintVitalRelease fails, blocking release builds.

## Recommended fix
Exclude androidx.fragment:fragment from Play Services dependencies (unused), or upgrade the transitive Fragment version / add a documented lint suppression.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: excluded transitive androidx.fragment:fragment from firebase-messaging. Verified by lint (0 errors).
