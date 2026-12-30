# 87: God ViewModel and single 148-field BunchUiState invalidate every screen on any change

**Area:** Android UI & ViewModel  
**Severity:** Architecture  
**Source:** audit `ui A1`  
**Status:** needs-triage  
**Related:** 65 (ui H1), 75 (ui H11), 60 (data A3)

## Problem
BunchViewModel.kt (851 lines) plus 7 extension files (AppLockFlows 182, AuthFlows 445, ChatListFlows 201, ChatModeration 335, DirectoryFlows 493, MessageActions 425, SettingsFlows 298) is ~2,800 lines and ~100 public methods in one AndroidViewModel mixing auth, sync/presence, UI state, theme/icon persistence, file I/O, clipboard/intents, PIN security, validation and navigation. No per-screen state holders; every screen consumes the whole BunchUiState with unstable List/Map/Set fields.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt`
- `app/src/main/java/com/bunch/ui/BunchUiState.kt:42-148`
- `app/src/main/java/com/bunch/BunchAppRoot.kt:45-294`

## Impact
Any _state.update invalidates all composed screens; poor navigability, slow builds and high regression risk.

## Recommended fix
Split into feature-scoped ViewModels or state holders (ChatSessionState, OnboardingState, AppLockState, SettingsState, NavigationState) exposing narrow StateFlows; move Context/Intent/file helpers into injected use cases.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
