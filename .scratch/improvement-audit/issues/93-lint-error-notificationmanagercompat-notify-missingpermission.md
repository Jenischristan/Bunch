# 93: Lint error: NotificationManagerCompat.notify() MissingPermission

**Area:** Build, push, config & tooling  
**Severity:** High  
**Source:** audit `config H2b`  
**Status:** needs-triage  

## Problem
PushNotifications.show calls notify() after an indirect isPermissionGranted() helper that lint cannot verify; this is also a real check-to-use TOCTOU if the user revokes POST_NOTIFICATIONS between check and notify.

## Evidence
- `app/src/main/java/com/bunch/push/PushNotifications.kt:74,84-86`
- `app/build/reports/lint-results-debug.txt:1-13`

## Impact
Potential SecurityException crash and failing lintVitalRelease.

## Recommended fix
Keep the permission check, wrap notify() in try/catch (SecurityException), and annotate @SuppressLint("MissingPermission") with justification.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: notify() handles SecurityException with @SuppressLint("MissingPermission") and justification. Verified by lint (0 errors).
