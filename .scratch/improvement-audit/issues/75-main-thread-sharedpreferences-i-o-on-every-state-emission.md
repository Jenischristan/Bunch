# 75: Main-thread SharedPreferences I/O on every state emission

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H11`  
**Status:** needs-triage  
**Related:** 87 (ui A1)

## Problem
_state.collect { s -> ... store.loadMutedChatIds() ... store.loadNotificationsEnabled() ... } runs on viewModelScope (Main) for every _state.update — including every search keystroke, selection change and message send — performing synchronous prefs reads/writes plus PushRuntime.update.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:118-129`

## Impact
Main-thread disk I/O on high-frequency UI state changes can cause jank and dropped frames.

## Recommended fix
Derive muted/notifications/activeChatId with map { ... }.distinctUntilChanged() so prefs are touched only when those values change, and move disk I/O to Dispatchers.IO.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
