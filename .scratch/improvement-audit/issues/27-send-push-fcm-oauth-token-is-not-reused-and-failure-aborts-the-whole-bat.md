# 27: send-push FCM OAuth token is not reused and failure aborts the whole batch

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M16`  
**Status:** needs-triage  

## Problem
fcmAccessToken is called per invocation outside the per-job try/catch; a transient OAuth error returns 500 and leaves all jobs pending, and no token caching is done despite the ~1-hour token lifetime.

## Evidence
- `supabase/functions/send-push/index.ts:36-78,166`

## Impact
OAuth rate limits/latency on every drain; one transient auth failure strands the entire pending queue.

## Recommended fix
Cache the OAuth access token in module scope with an expiry margin, and handle OAuth errors with a structured response so a scheduled retry can recover.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
