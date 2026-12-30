# 40: Attachment signed-URL hydration is capped at 20 paths and missing on Realtime inserts

**Area:** Android data & workspace  
**Severity:** High  
**Source:** audit `data H3`  
**Status:** needs-triage  

## Problem
hydrateAttachmentUrls takes .distinct().take(20) so any additional attachment keeps uriString = null; RemoteJson.decodeFile drops storagePath, so those attachments cannot be reopened. runCatching { ... }.getOrDefault(emptyMap()) silently hides hydration failures, and Realtime Insert messages go straight through MessageDto.toChatMessage with no hydration.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:421-440,98-105`
- `app/src/main/java/com/bunch/data/remote/MessageDtoMapping.kt:26`
- `app/src/main/java/com/bunch/data/remote/RemoteModels.kt:206-219`

## Impact
Attachments beyond the first 20 distinct paths appear blank, and newly arrived Realtime attachments stay blank until a later refresh.

## Recommended fix
Batch all distinct paths (e.g. chunked(50)) with no 20 cap; carry storagePath in FileAttachment (or hydrate in RealtimeWorkspaceDecoder); log/surface hydration failures instead of returning emptyMap().

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
