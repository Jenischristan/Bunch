# 34: push_recipients_for_message uses 'Sent an attachment' fallback for any empty-body message

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L7`  
**Status:** needs-triage  

## Problem
The fallback title is applied whenever body is empty, including poll and shared-contact messages, not just file attachments.

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:162-169`

## Impact
Push previews for polls and shared contacts misleadingly say 'Sent an attachment'.

## Recommended fix
Choose the fallback title based on message kind (file vs poll vs contact).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
