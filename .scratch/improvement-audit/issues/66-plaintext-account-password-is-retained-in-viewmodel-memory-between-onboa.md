# 66: Plaintext account password is retained in ViewModel memory between onboarding steps

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H2`  
**Status:** needs-triage  

## Problem
pendingPasswordPlain = pw is held as a String field for the Activity lifetime; it is cleared on sign-up success and logout, but not on sign-up failure (catch at 308-310) nor when the user navigates back via onboardingBack().

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:78`
- `app/src/main/java/com/bunch/ui/viewmodel/AuthFlows.kt:221,259-269,294,308-310,380`

## Impact
The raw password remains in a heap dump after a failed or abandoned sign-up.

## Recommended fix
Avoid hoisting the raw password across steps (re-prompt on the final step), or use a CharArray cleared in finally on success, error and back navigation.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
