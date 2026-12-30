# 37: chat-attachments bucket has allowed_mime_types = null

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L10`  
**Status:** needs-triage  

## Problem
The storage bucket permits uploads of any MIME type by chat members, including HTML/SVG.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1244`

## Impact
Malicious active content can be hosted on the app's storage domain if URLs are opened in a browser.

## Recommended fix
Set an explicit allowlist of safe image/audio/video/document MIME types and serve attachments with Content-Disposition: attachment where appropriate.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
