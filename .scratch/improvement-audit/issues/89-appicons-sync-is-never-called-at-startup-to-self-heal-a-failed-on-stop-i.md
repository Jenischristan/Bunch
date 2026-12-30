# 89: AppIcons.sync is never called at startup to self-heal a failed ON_STOP icon switch

**Area:** Android UI & ViewModel  
**Severity:** Architecture  
**Source:** audit `ui A3`  
**Status:** needs-triage  

## Problem
The 'icon updates when you leave the app' behavior is intentional (SettingsFlows.kt:293-298, MainActivity.kt:120-126), but AppIcons.sync is not called on startup, so a missed or failed ON_STOP alias switch leaves the icon inconsistent.

## Evidence
- `app/src/main/java/com/bunch/AppIcons.kt:50-75`
- `app/src/main/java/com/bunch/ui/viewmodel/SettingsFlows.kt:293-298`
- `app/src/main/java/com/bunch/MainActivity.kt:120-126`

## Impact
Launcher icon can remain stale if the app is killed before ON_STOP completes the alias switch.

## Recommended fix
Call AppIcons.sync at startup (e.g. in MainActivity.onCreate) so the active alias self-heals.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
