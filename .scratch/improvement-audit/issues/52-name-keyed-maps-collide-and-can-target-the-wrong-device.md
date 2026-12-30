# 52: Name-keyed maps collide and can target the wrong device

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M10`  
**Status:** needs-triage  
**Related:** 60 (data A3)

## Problem
usernames, picsMap and personInfo are keyed by display name; group description writes personInfo[displayName] = PersonInfo(bio = chat.description), overwriting a person's bio/birthday/phone. deviceKeys = devices.associate { displayDevice(it).name to it.device_key } collides on duplicate device names and SettingsFlows deletes by workspace.deviceKeys[dev.name].

## Evidence
- `app/src/main/java/com/bunch/data/remote/RemoteWorkspaceMapper.kt:58-94,162-164,217-230,247`
- `app/src/main/java/com/bunch/ui/viewmodel/SettingsFlows.kt:133`

## Impact
Deleting a device with a duplicate display name can revoke the wrong device's session; identical user names overwrite profile details.

## Recommended fix
Key lookup maps by profile/user/device ID, carry IDs on DeviceEntry and call sites, and disambiguate duplicate device display names.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
