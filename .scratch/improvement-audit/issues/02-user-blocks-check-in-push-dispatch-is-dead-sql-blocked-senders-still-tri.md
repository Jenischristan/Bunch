# 02: user_blocks check in push dispatch is dead SQL — blocked senders still trigger pushes

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H1`  
**Status:** needs-triage  
**Related:** 28 (backend L1), 95 (config H3)

## Problem
replaceBlockedNames inserts only owner_id and name (profile_id is always NULL). push_recipients_for_message checks b.profile_id = m.sender_id for normal messages and a name comparison only when m.sender_id is null — but for null sender_id the left-joined sp.full_name is also null, so coalesce(...,'') = '' never matches a real name.

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:190-197`
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:562-572`
- `docs/guides/push-notifications.md:15`

## Impact
The documented blocked-sender push exclusion never evaluates to false; blocked users keep sending FCM notifications.

## Recommended fix
Resolve the blocked target to a profile_id at block time, or join profiles p on lower(p.full_name) = lower(b.name) when b.profile_id is null, and test b.profile_id = m.sender_id or (b.profile_id is null and exists (...)). Add an integration test for name-based blocks.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
