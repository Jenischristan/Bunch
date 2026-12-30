# 24: No pg_net extension declaration and brittle GUC-based Cloud dispatch configuration

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** Medium  
**Source:** audit `backend M13`  
**Status:** needs-triage  
**Related:** 103 (config M8)

## Problem
No migration runs create extension if not exists pg_net; dispatch relies on the platform preinstalling it. On Cloud, Authorization is sent only when app.settings.service_role_key is set, otherwise JWT-verified send-push returns 401. net.http_post is fire-and-forget with no net._http_response collection.

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:228-255`
- `docs/guides/push-notifications.md:42-45`

## Impact
On a DB without pg_net every push job insert fails; misconfigured Cloud GUCs silently stop all pushes.

## Recommended fix
Explicitly declare create extension if not exists pg_net with schema extensions (or match the stack schema), document/assert functions_url + service_role_key as deploy prerequisites (or store in vault), monitor net._http_response, and add a cron drain fallback.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
