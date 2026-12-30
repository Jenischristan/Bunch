# 63: AppLock PIN is an unsalted, single-round SHA-256 with unlimited guesses

**Area:** Android UI & ViewModel  
**Severity:** Critical  
**Source:** audit `ui C1`  
**Status:** needs-triage  
**Related:** 67 (ui H3), 57 (data L4)

## Problem
hashAppLockPinImpl = store.sha256("bunch_applock_v1|$pin") with a fixed public prefix, no salt and no KDF iterations; submitAppLockPinImpl has no attempt counter, backoff or lockout. A 4-digit PIN has 10,000 possibilities.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/AppLockFlows.kt:71,82-99`
- `app/src/main/java/com/bunch/data/BunchData.kt:68,71-74`

## Impact
Anyone who can read bunch_lagoon_prefs (rooted device, backup extraction, ADB backup on older APIs) can brute-force the PIN offline in milliseconds, or guess online without limit.

## Recommended fix
Replace with a salted slow KDF (PBKDF2/bcrypt/Argon2) using a random per-install salt, ideally wrapping a Keystore-backed key requiring user authentication; add a failed-attempt counter with escalating delay/lockout in submitAppLockPinImpl.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: Salted PBKDF2WithHmacSHA256 PIN hashing with legacy SHA-256 migration plus escalating failed-attempt lockout persisted in BunchLocalStore. Verified with BunchViewModelTest.
