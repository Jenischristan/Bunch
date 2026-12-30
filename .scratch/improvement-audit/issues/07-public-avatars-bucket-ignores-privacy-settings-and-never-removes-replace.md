# 07: Public avatars bucket ignores privacy settings and never removes replaced images

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H6`  
**Status:** needs-triage  

## Problem
The avatars bucket is public = true with avatars_public_read for select to public; uploads use a fresh timestamped filename (avatar-{epoch}-{uuid}.{ext}) and update_my_profile never deletes the previous object. Replacing a URL or setting photo_privacy='Nobody' does not revoke access to prior URLs.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1237,1241-1249`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:813-817`

## Impact
Once an avatar URL is known (via H2, H5, prior shared chat or old lookup_profile), the image remains publicly fetchable forever even after a privacy change or photo replacement.

## Recommended fix
Delete the previous avatars/{uid}/... object when avatar_url changes, or serve avatars through signed URLs from a private bucket gated by can_view_avatar; re-evaluate whether public read is needed at all.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
