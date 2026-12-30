# 01: Phone identity is never verified and change_my_phone self-confirms arbitrary numbers

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Critical  
**Source:** audit `backend C1`  
**Status:** wontfix  
**Related:** 13 (backend M2), 14 (backend M3), 19 (backend M8)

## Problem
supabase/config.toml disables OTP confirmation for both SMS and email and ships dummy Twilio credentials, while change_my_phone sets phone_confirmed_at = now() and identities.phone_verified = true for any client-supplied number after checking only that no other auth.users row has it.

## Evidence
- `supabase/config.toml:226,257-265,292-296`
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1118-1153`
- `docs/quick-start.md:20`

## Impact
Phone is the login identifier, the recovery-code lookup key (redeem_recovery_code at init:1058-1059) and the contact-discovery key (lookup_profile). In any non-local deployment users can claim numbers they do not own, impersonate contacts, and take over accounts via recovery.

## Recommended fix
Enable real SMS OTP verification in production config (enable_confirmations = true, real provider). Implement change_my_phone as a two-step challenge/verify flow via GoTrue/auth.verify or an Edge Function, and never set phone_confirmed_at or phone_verified from a client-callable RPC.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

## Comments

- User decision: no OTP/phone-verification feature is wanted in this app; `change_my_phone` stays as-is and this finding is closed as `wontfix` (local/dev signup with arbitrary phone numbers is intentional).

Completed: Closed as wontfix by user decision: no OTP / phone-verification feature is wanted in this app.
