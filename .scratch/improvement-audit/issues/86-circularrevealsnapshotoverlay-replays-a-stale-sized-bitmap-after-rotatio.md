# 86: CircularRevealSnapshotOverlay replays a stale-sized bitmap after rotation

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M10`  
**Status:** needs-triage  

## Problem
revealSnapshot is a Bitmap captured via PixelCopy at the pre-rotation window size and stored in activity composition state; remember(snapshot) and LaunchedEffect(snapshot) restart the 500ms animation with the old bitmap drawn into the new window size on configuration change.

## Evidence
- `app/src/main/java/com/bunch/ui/components/BunchOverlays.kt:85-138`
- `app/src/main/java/com/bunch/MainActivity.kt:98-100,177-190`

## Impact
Visual glitch / stretched reveal animation when rotating during app launch.

## Recommended fix
Clear revealSnapshot on configuration change or key it by window size, and skip the overlay if bitmap dimensions differ from current size.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
