# 72: Modal bottom sheets have no BackHandler; back navigates the screen behind them

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H8`  
**Status:** needs-triage  

## Problem
Every other overlay (FilesPickerSheet, ImagePickerSheet, CreatePollSheet, ShareContactSheet, ImageLightboxOverlay) registers BackHandler(onBack = onDismiss), but BunchBottomSheetOverlay does not.

## Evidence
- `app/src/main/java/com/bunch/ui/components/BunchBottomSheetOverlay.kt:60-268`
- `app/src/main/java/com/bunch/ui/screens/FilesPickerSheet.kt:62`
- `app/src/main/java/com/bunch/ui/screens/ImagePickerSheet.kt:67`
- `app/src/main/java/com/bunch/ui/screens/CreatePollSheet.kt:65`
- `app/src/main/java/com/bunch/ui/screens/ShareContactSheet.kt:70`
- `app/src/main/java/com/bunch/ui/screens/ImageLightboxOverlay.kt:56`

## Impact
While an ActionSheet or FormSheet is open, system back falls through to ChatScreen/ProfileScreen/MainShellScreen BackHandlers, navigating behind the modal instead of dismissing it.

## Recommended fix
Add BackHandler(enabled = visibleDialog != null && isShown) { onDismiss() } inside BunchBottomSheetOverlay.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
