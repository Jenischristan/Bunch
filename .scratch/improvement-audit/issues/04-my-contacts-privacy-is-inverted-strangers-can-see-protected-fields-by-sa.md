# 04: "My contacts" privacy is inverted — strangers can see protected fields by saving you as a contact

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H3`  
**Status:** needs-triage  
**Related:** 08 (backend H7), 05 (backend H4)

## Problem
private.can_view_profile_field(p_owner, p_setting) checks the viewer's contact list (c.owner_id = v_me) instead of p_owner's contact list; the shared-chat clause additionally exposes online/seen to any group co-member.

## Evidence
- `supabase/migrations/20261227010000_fix_ticks_presence_devices_and_support.sql:203-216`
- `supabase/migrations/20261226123500_enforce_privacy_settings.sql:34-39`
- `supabase/migrations/20261226150000_owner_always_sees_own_profile_fields.sql:45-49`

## Impact
photo_privacy/about_privacy/seen_privacy = 'My contacts' does not let the owner control who sees those fields; anyone who saves the owner as a contact can see them, and H7 makes creating a shared chat with any user trivial.

## Recommended fix
Check c.owner_id = p_owner and c.contact_id = v_me for the owner's contact list (or require mutual contacts in both directions). Decide and document whether shared-chat presence should override 'My contacts'.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
