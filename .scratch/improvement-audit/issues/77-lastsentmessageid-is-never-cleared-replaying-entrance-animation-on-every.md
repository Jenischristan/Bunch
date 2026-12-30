# 77: lastSentMessageId is never cleared, replaying entrance animation on every scroll-back

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M1`  
**Status:** needs-triage  

## Problem
lastSentMessageId is set once on send and never reset, so animateEntrance = msg.id == state.lastSentMessageId stays true forever; when the row leaves and re-enters LazyColumn (or rotates/switches chats), Animatable(16f)/Animatable(0.3f) replays.

## Evidence
- `app/src/main/java/com/bunch/ui/BunchUiState.kt:96`
- `app/src/main/java/com/bunch/ui/viewmodel/MessageActions.kt:297`
- `app/src/main/java/com/bunch/ui/screens/ChatScreen.kt:353`
- `app/src/main/java/com/bunch/ui/screens/ChatMessageRow.kt:102-110`

## Impact
Sent-message animation replays unexpectedly on scroll and configuration changes.

## Recommended fix
Consume the one-shot event in ViewModel (clear lastSentMessageId after dispatch) or emit a nonce per send so each message animates exactly once.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
