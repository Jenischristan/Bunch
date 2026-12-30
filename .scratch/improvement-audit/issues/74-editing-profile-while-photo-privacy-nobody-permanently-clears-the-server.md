# 74: Editing profile while photo privacy = 'Nobody' permanently clears the server avatar

**Area:** Android UI & ViewModel  
**Severity:** High  
**Source:** audit `ui H10`  
**Status:** needs-triage  

## Problem
EditMe initializes photoUri = state.mePhoto, which is null when can_view_avatar returns false even for the owner. uploadAvatarIfNeeded(null) returns null, updates["avatar_url"] = null, and update_my_profile treats a present avatar_url key as an overwrite.

## Evidence
- `app/src/main/java/com/bunch/ui/viewmodel/DirectoryFlows.kt:172-187`
- `app/src/main/java/com/bunch/ui/screens/NewChatScreens.kt:565`
- `app/src/main/java/com/bunch/ui/BunchViewModel.kt:579-598`
- `app/src/main/java/com/bunch/data/remote/RemoteWorkspaceMapper.kt:238`
- `supabase/migrations/20261226123500_enforce_privacy_settings.sql:28-30,108,147`

## Impact
Saving any profile field while photo privacy hides the avatar deletes the stored avatar permanently.

## Recommended fix
Only include avatar_url in updates when a local content:/file: URI was actually uploaded or the user explicitly chose to remove the photo; never write back a null derived from a privacy-masked mePhoto.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
