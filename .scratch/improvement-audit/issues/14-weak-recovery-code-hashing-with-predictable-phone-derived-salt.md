# 14: Weak recovery-code hashing with predictable phone-derived salt

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M3`  
**Status:** needs-triage  

## Problem
rotate_recovery_code uses v_salt := coalesce(profiles.phone, '') (empty for phone-less accounts) and encode(digest(salt || code, 'sha256'), 'hex'); handle_new_user also accepts recovery_salt/recovery_hash from client raw_user_meta_data.

## Evidence
- `supabase/migrations/20261225135614_init_bunch_schema.sql:1021-1036,1067,1089-1115,311-312,345-348`
- `supabase/migrations/20261227000000_delivery_devices_deleted_messages.sql:180-181`

## Impact
Fast unsalted-by-secret SHA-256 with a known salt makes offline recovery-code recovery trivial if profiles leak.

## Recommended fix
Generate a random 16+ byte salt with extensions.gen_random_bytes and use a slow KDF (argon2/bcrypt/scrypt, e.g. extensions.crypt(code, extensions.gen_salt('bf'))), plus rate limiting (M2). Do not trust client-supplied hash metadata.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
