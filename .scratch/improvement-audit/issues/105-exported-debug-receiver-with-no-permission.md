# 105: Exported debug receiver with no permission

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L2`  
**Status:** needs-triage  

## Problem
BunchPushDebugReceiver is exported="true" for com.bunch.messenger.DEBUG_PUSH with no android:permission; its action=token path logs the first 16 chars of the FCM token.

## Evidence
- `app/src/debug/AndroidManifest.xml:5-11`
- `app/src/debug/java/com/bunch/push/BunchPushDebugReceiver.kt:13-20`
- `app/build/reports/lint-results-debug.txt:225-235`

## Impact
Any app on the device can inject fake debug notifications or trigger token logging (debug builds only).

## Recommended fix
Protect with a signature-level permission or remove the receiver from debug builds shared outside the team.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
