# 61: BunchLocalStore mixes device preferences with account/protocol state

**Area:** Android data & workspace  
**Severity:** Architecture  
**Source:** audit `data A4`  
**Status:** needs-triage  
**Related:** 91 (config H1)

## Problem
The file doc says 'Device-local preferences only', but it also stores push_muted_chats, device_key and seen_support_message_ids, and couples to com.bunch.AppIcons.

## Evidence
- `app/src/main/java/com/bunch/data/BunchData.kt:17,62-65,166-171,217-227,262-279`

## Impact
Unclear ownership and backup/exclusion rules (see config H1), and support-protocol state is mixed with theme/PIN preferences.

## Recommended fix
Split into DevicePreferences and WorkspaceLocalState (or a SeenSupportStore behind the reconciler's persistence boundary) and align documentation.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
