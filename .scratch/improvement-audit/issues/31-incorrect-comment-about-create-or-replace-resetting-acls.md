# 31: Incorrect comment about CREATE OR REPLACE resetting ACLs

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Low  
**Source:** audit `backend L4`  
**Status:** needs-triage  

## Problem
20261226130000:214 claims CREATE OR REPLACE resets function ACLs; PostgreSQL actually preserves proacl on CREATE OR REPLACE FUNCTION. The subsequent revoke/grant blocks are harmless but unnecessary, and future replacements without explicit revoke keep old grants.

## Evidence
- `supabase/migrations/20261226130000_remove_demo_data_and_wire_support.sql:214`

## Impact
Misleading migration comment can cause incorrect security assumptions in future migrations.

## Recommended fix
Fix the comment and enforce an explicit revoke/grant policy in a migration checklist or lint.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
