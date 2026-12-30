# 19: Client-controlled signup metadata can spoof profiles.phone; concurrent username collisions fail signup

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M8`  
**Status:** needs-triage  
**Related:** 01 (backend C1), 03 (backend H2)

## Problem
handle_new_user takes v_phone := coalesce(nullif(v_meta ->> 'phone', ''), '+' || new.phone) and v_username from raw_user_meta_data without validating phone format or ownership; username collision handling is a non-atomic check-then-insert.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:297-341`
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:165-207`

## Impact
Users can claim a victim's phone string in metadata and appear in phone-based lookups/contact backfill; concurrent signups with the same username raise a unique violation.

## Recommended fix
Derive profiles.phone only from new.phone with normalization/validation (never client metadata), and wrap username allocation in a retry loop catching unique_violation (or use a collision-resistant default).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
