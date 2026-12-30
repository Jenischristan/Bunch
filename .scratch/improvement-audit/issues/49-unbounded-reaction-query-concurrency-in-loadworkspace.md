# 49: Unbounded reaction-query concurrency in loadWorkspace

**Area:** Android data & workspace  
**Severity:** Medium  
**Source:** audit `data M7`  
**Status:** needs-triage  

## Problem
Message page queries are throttled by Semaphore(8), but loadReactionsForMessages launches one async per 50 message IDs with no bound — for 100 chats x 50 messages that is 100 simultaneous PostgREST requests.

## Evidence
- `app/src/main/java/com/bunch/data/remote/SupabaseWorkspaceAdapter.kt:407-419,302-317`

## Impact
Connection pool exhaustion and rate limiting during workspace sync on larger accounts.

## Recommended fix
Reuse the same semaphore or chunk with bounded concurrency.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
