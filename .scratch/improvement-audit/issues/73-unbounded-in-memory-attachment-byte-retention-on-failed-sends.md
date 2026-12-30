# 73: Unbounded in-memory attachment byte retention on failed sends

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H9`  
**Status:** needs-triage  
**Related:** 53 (data M11)

## Problem
remoteAttachmentBytes: MutableMap<String, ByteArray> holds full bytes for every pending send. Entries are removed only on successful submit, CancelLocalMessage or stopRemoteSync; failed sends break out of the FIFO loop without eviction and block all later sends forever.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:79,354-384,459`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:177-181,267,291`

## Impact
Repeated failures or offline large attachments accumulate unbounded ByteArray memory, and one permanently rejected send head-of-line blocks the entire outbound queue.

## Recommended fix
Persist pending attachment bytes to a cache file keyed by message ID instead of heap, enforce a size/count cap, and drop or expire failed sends after a retry deadline with user feedback.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
