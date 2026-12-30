# 106: Deep-link bunch://chat on exported MainActivity is unauthenticated

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L3`  
**Status:** needs-triage  

## Problem
Any app can launch bunch://chat?bunch_chat_id=... to jump to a chat; drainPendingPushChat checks only that the chat exists in the loaded Workspace, not intent provenance. All 24 icon activity-alias entries are also exported (standard for LAUNCHER aliases).

## Evidence
- `app/src/main/AndroidManifest.xml:27-39`
- `app/src/main/java/com/bunch/MainActivity.kt:70-71`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:137-150`

## Impact
Limited impact (only known chats) but the BROWSABLE intent filter is unnecessary exposure.

## Recommended fix
If deep links are not a public feature, drop the BROWSABLE intent-filter and rely solely on the PUSH_CHAT_ID_EXTRA set by AndroidPushNotifier.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
