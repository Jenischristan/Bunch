# 12: send-push Edge Function has no authentication or JWT verification

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M1`  
**Status:** needs-triage  
**Related:** 09 (backend H8), 103 (config M8)

## Problem
Deno.serve never checks Authorization; local serving uses --no-verify-jwt and the deployed function has no caller check either, yet it reads/writes with service-role privileges and drains FCM pending jobs.

## Evidence
- `supabase/functions/send-push/index.ts:120-205`
- `docs/guides/push-notifications.md:37`

## Impact
Any party knowing the function URL can trigger unbounded FCM sends and service-role DB reads/writes on demand.

## Recommended fix
Verify a shared secret or Supabase JWT (Authorization: Bearer <service_role_key> or x-internal-secret) at the top of Deno.serve, and enable JWT verification on the deployed function.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
