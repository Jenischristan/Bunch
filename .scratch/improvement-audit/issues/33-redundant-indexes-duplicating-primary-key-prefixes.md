# 33: Redundant indexes duplicating primary key prefixes

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L6`  
**Status:** needs-triage  

## Problem
message_reactions_message_id_idx duplicates the PK prefix (message_id, user_id); deleted_messages_user_idx duplicates the PK prefix (user_id, message_id).

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:120`
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:70`

## Impact
Extra index storage and write overhead with no query benefit.

## Recommended fix
Drop the redundant indexes and add the actually missing cascade indexes from backend M10.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
