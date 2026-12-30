# 56: toRemoteSettings sends domain fields that are intentionally device-local

**Area:** Android data & workspace  
**Severity:** Low  
**Source:** audit `data L3`  
**Status:** needs-triage  

## Problem
AppSettings.toRemoteSettings() omits theme_mode, color_scheme and doodle_style even though SettingsDto defines them and UpdateSettings carries a full AppSettings; applyRemoteWorkspace immediately overwrites those three with device-local values.

## Evidence
- `app/src/main/java/com/bunch/data/remote/WorkspacePayloads.kt:10-25`
- `app/src/main/java/com/bunch/data/remote/RemoteModels.kt:99-118`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:326-337`

## Impact
The command/serialization contract implies sync that does not happen; potential confusion when adding new settings.

## Recommended fix
Define a narrow RemoteSettingsUpdate DTO for AccountAction.UpdateSettings containing only synced columns.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
