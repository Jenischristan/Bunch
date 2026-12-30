# 57: loadDeviceKey() performs blocking SharedPreferences commit() in ViewModel constructor

**Area:** Android data & workspace  
**Severity:** Low  
**Source:** audit `data L4`  
**Status:** needs-triage  
**Related:** 91 (config H1), 63 (ui C1)

## Problem
The main-thread BunchViewModel constructor calls BunchLocalStore.loadDeviceKey(), which uses commit() rather than apply().

## Evidence
- `app/src/main/java/com/bunch/data/BunchData.kt:217-227`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:69`

## Impact
Blocking disk I/O on the main thread during app startup.

## Recommended fix
Use apply() for non-critical writes, or move loadDeviceKey() off the main thread during async session bootstrap.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
