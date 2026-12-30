# 67: AppLock leaves the real UI composed and lacks FLAG_SECURE

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H3`  
**Status:** needs-triage  
**Related:** 63 (ui C1)

## Problem
AppLockScreen is layered on top of all live screens; an opaque background hides them visually, but they remain in composition, keep receiving state updates, keep BackHandlers registered and remain in the accessibility/semantics tree. MainActivity never sets FLAG_SECURE.

## Evidence
- `app/src/main/java/com/bunch/BunchAppRoot.kt:83-293,269-285`
- `app/src/main/java/com/bunch/ui/screens/AppLockScreen.kt:134-139`
- `app/src/main/java/com/bunch/MainActivity.kt:68-90`

## Impact
TalkBack can traverse chat content while locked; Recents/Overview snapshots and screenshots expose chat content.

## Recommended fix
Gate content layers on appLockMode == null (or apply Modifier.semantics { invisibleToUser() } plus disable interaction) and toggle FLAG_SECURE on the window whenever AppLock is enabled/locked.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: Unlocked content is removed from composition when App Lock is active and MainActivity toggles FLAG_SECURE. Verified with AppLockUiBehaviorTest.
