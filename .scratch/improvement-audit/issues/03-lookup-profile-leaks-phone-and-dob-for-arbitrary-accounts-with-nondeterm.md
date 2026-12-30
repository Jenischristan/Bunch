# 03: lookup_profile leaks phone and dob for arbitrary accounts with nondeterministic suffix matching

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H2`  
**Status:** needs-triage  

## Problem
The SECURITY DEFINER lookup_profile RPC granted to authenticated bypasses private.can_view_profile entirely, masks only avatar_url/bio, returns p.phone and p.dob, and matches profiles using a leading-wildcard LIKE on the last 10 digits with limit 1 and no ORDER BY.

## Evidence
- `supabase/migrations/20261226140000_fix_presence_receipts_and_privacy.sql:49-80`

## Impact
Any authenticated user knowing a username can harvest that person's phone number and date of birth; phone-suffix collisions return an arbitrary row; leading-wildcard LIKE forces a full profiles scan on every lookup.

## Recommended fix
Enforce private.can_view_profile(p.id) (or exact full-phone / mutual-contact only), omit or privacy-gate phone and dob in discovery results, add deterministic ORDER BY p.id, and index a normalized/reversed phone column if suffix lookup must remain.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
