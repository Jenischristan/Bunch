# 36: send-push ignores req.method

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L9`  
**Status:** needs-triage  

## Problem
Deno.serve drains pending jobs regardless of HTTP method, so GET requests trigger job processing.

## Evidence
- `supabase/functions/send-push/index.ts:120`

## Impact
Unintended side effects from GET/preflight requests and easier abuse.

## Recommended fix
Reject non-POST requests with 405 Method Not Allowed.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
