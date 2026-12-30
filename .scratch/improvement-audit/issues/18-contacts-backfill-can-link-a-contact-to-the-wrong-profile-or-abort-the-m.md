# 18: contacts backfill can link a contact to the wrong profile or abort the migration

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M7`  
**Status:** needs-triage  

## Problem
20261226123000 uses UPDATE ... FROM public.profiles p with no deterministic match or LIMIT 1, matching like '%' || right(regexp_replace(coalesce(p.phone,''), '\D','','g'), 10); short numbers produce short suffixes matching many profiles, and multiple matches can violate contacts_owner_contact_idx.

## Evidence
- `supabase/migrations/20261226123000_link_contacts_to_profiles.sql:5-17`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:136`

## Impact
Wrong contact-profile links grant strangers can_view_profile / 'My contacts' visibility (see backend H3); duplicate matches abort the migration.

## Recommended fix
Match only on exact normalized phone or exact username, require uniqueness with DISTINCT ON / explicit tie-breaking, and add AND NOT EXISTS (...) guarding the unique contact index.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
