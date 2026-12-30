# 08: Any user can force a 1:1 chat with any other user, unlocking profile and presence visibility

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H7`  
**Status:** needs-triage  
**Related:** 04 (backend H3), 05 (backend H4)

## Problem
get_or_create_direct_chat checks only that target profile exists and then inserts chat_members for both users; there is no contact, consent, block or can_view_profile check. Combined with the shared-chat clause in can_view_profile and H3/H5, membership alone unlocks private fields.

## Evidence
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:8-56`
- `supabase/migrations/20261226130000_remove_demo_data_and_wire_support.sql:20-25`

## Impact
An attacker can unilaterally create a chat with any user to read their visible_profiles row (phone, dob, name), bypass 'My contacts' online/seen privacy, and send unsolicited messages and pushes.

## Recommended fix
Require a pre-existing relationship (mutual contact or accepted invite) to initiate a 1:1 chat, and enforce user_blocks in both get_or_create_direct_chat and messages_insert_member.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
