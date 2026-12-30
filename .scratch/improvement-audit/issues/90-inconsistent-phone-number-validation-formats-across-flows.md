# 90: Inconsistent phone number validation formats across flows

**Area:** Android UI & ViewModel  
**Severity:** Architecture  
**Source:** audit `ui A4`  
**Status:** needs-triage  

## Problem
submitPhoneImpl accepts 6-12 digits for non-IN numbers, while openChangePhoneSheetImpl validates ^\+\d[\d ]{6,17}$.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/AuthFlows.kt:236-248`
- `app/src/main/java/com/bunch/ui/viewmodel/SettingsFlows.kt:223`

## Impact
A number accepted at signup can be rejected when changing phone (or vice versa).

## Recommended fix
Define one shared phone normalization and validation function used by all flows and the backend.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
