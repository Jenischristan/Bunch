# 28: Push and quick-start docs contradict the current backend behavior

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L1`  
**Status:** needs-triage  
**Related:** 02 (backend H1), 108 (config L5)

## Problem
docs/guides/push-notifications.md:15 claims blocked senders are excluded (false per backend H1) and docs/quick-start.md:20 claims the signup trigger creates a 'This phone' device, but 20261227000000 removed that and the client calls register_device.

## Evidence
- `docs/guides/push-notifications.md:15`
- `docs/quick-start.md:20`
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:97,158-218`

## Impact
Developers rely on documentation that does not describe enforced behavior.

## Recommended fix
Update both docs after fixing H1; add a docs-check step or generate behavior notes from migrations.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
