# 13: Anonymous phone/username enumeration and unthrottled recovery-code redemption

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M2`  
**Status:** needs-triage  
**Related:** 14 (backend M3), 01 (backend C1)

## Problem
check_phone_registered, username_available and redeem_recovery_code are granted to anon; redeem_recovery_code has no rate limit, lockout or attempt counter and distinguishes 'Account not found.' from 'That recovery code doesn't match.'. GoTrue's auth.rate_limit does not apply to PostgREST RPC calls.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:615-626,628-639,1038-1087,1214-1216`
- `supabase/config.toml:197-211`

## Impact
Attackers can enumerate registered phone numbers and brute-force recovery codes without throttling.

## Recommended fix
Move checks behind a rate-limited Edge Function (or authenticated-only + captcha); add recovery_code_attempts/locked_until updated atomically under FOR UPDATE; return a generic error for unknown phone and wrong code.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
