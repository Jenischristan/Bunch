# 09: Statement-level pg_net dispatch and non-atomic drain cause duplicate pushes, head-of-line blocking and unbounded retries

**Area:** Backend (SQL / RLS / Edge Function)  
**Severity:** High  
**Source:** audit `backend H8`  
**Status:** needs-triage  
**Related:** 95 (config H3), 103 (config M8), 22 (backend M11), 36 (backend L9)

## Problem
push_jobs_dispatch is AFTER INSERT FOR EACH STATEMENT, so Postgres fires even when queue_push_notifications inserts zero rows; send-push selects up to 100 pending jobs without row locks or claim state, PATCHes sequentially without checking response.ok, and resets non-token errors to pending with no attempts cap or backoff.

## Evidence
- `supabase/migrations/20261229000000_push_notifications.sql:125-126,202-255`
- `supabase/functions/send-push/index.ts:135-201`

## Impact
Every message — including self-chats and all-muted chats — fires an HTTP request; concurrent invocations send the same FCM notification twice and lose attempt counts; one permanently failing job at the head of order=created_at.asc&limit=100 blocks all newer jobs indefinitely.

## Recommended fix
Make dispatch coalescing/debounced (fire only when rows were inserted, or use a cron drain). In send-push, atomically claim jobs (update ... where status='pending' returning * with FOR UPDATE SKIP LOCKED or a 'sending' lease), cap attempts (e.g. 5) and move poison jobs to 'failed', check PATCH response.ok, and cache/refresh the FCM OAuth token.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
