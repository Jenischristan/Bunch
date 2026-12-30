# 15: add_chat_members can turn a direct chat into a multi-member chat

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M4`  
**Status:** needs-triage  

## Problem
add_chat_members authorizes only private.is_chat_admin, and get_or_create_direct_chat makes the creator admin of kind='direct' chats; chats.kind stays 'direct' with direct_key set after a third member is added, and push dispatch labels is_group = false.

## Evidence
- `supabase/migrations/20261228000000_group_system_messages.sql:64-111`
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:45-47`
- `supabase/migrations/20261229000000_push_notifications.sql:171`

## Impact
Breaks the 2-member direct-chat invariant, mislabels notifications, and can confuse UI/direct lookup.

## Recommended fix
Require kind='group' in add_chat_members, update_chat_details and set_chat_admin; add a trigger or CHECK-enforced invariant that direct chats have exactly 1-2 members.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
