# 103: pg_net dispatch has no explicit extension creation and fragile Cloud auth

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M8`  
**Status:** needs-triage  
**Related:** 09 (backend H8), 24 (backend M13)

## Problem
dispatch_push_notifications calls net.http_post with search_path = '', but no migration or supabase/config.toml creates pg_net; on Cloud, Authorization is sent only if app.settings.service_role_key is set, otherwise JWT-verified send-push returns 401.

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:228-255`
- `docs/guides/push-notifications.md:42-45`

## Impact
Every push job insert fails on a DB where pg_net is not pre-enabled; Cloud pushes silently stop if GUCs are misconfigured.

## Recommended fix
Add create extension if not exists pg_net with schema net; (or qualify extensions.net.http_post matching the stack), document/assert app.settings.functions_url + service_role_key as deploy prerequisites, and check net.http_post errors via net._http_response.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
