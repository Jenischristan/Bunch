# 68: Auto-lock is bypassed when signing in after a remote session revocation

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H4`  
**Status:** needs-triage  

## Problem
finishSplash calls finishAuth(lockImmediately = _state.value.appLockEnabled), but submitLoginImpl and finishRecoveryCodeStepImpl call finishAuth() with lockImmediately = false. handleRemoteSignOut() does not clear appLockEnabled or the PIN hash.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:183,396-414`
- `app/src/main/java/com/bunch/ui/viewmodel/AuthFlows.kt:131,315,321-338`

## Impact
After a device is removed remotely, logging back in opens the app unlocked despite AppLock being enabled.

## Recommended fix
Pass lockImmediately = _state.value.appLockEnabled in all authentication completion paths, or read appLockEnabled directly inside finishAuthImpl.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
