# 54: formatDateHeader is wrong across DST spring-forward and for future timestamps

**Area:** Android data & workspace  
**Severity:** Low  
**Source:** audit `data L1`  
**Status:** needs-triage  

## Problem
diffDays = (dayStartNow - dayStartMs) / (24 * 60 * 60 * 1000L) uses millisecond arithmetic on local midnights; on a 23-hour day yesterday's midnight is 23h behind so diffDays = 0 -> 'Today'; negative differences (clock-skewed future created_at) also yield 0 -> 'Today'.

## Evidence
- `app/src/main/java/com/bunch/data/MessageDates.kt:26-53`

## Impact
Date headers are mislabeled on DST transition days and with future-dated server/client timestamps.

## Recommended fix
Compute day difference with ChronoUnit.DAYS.between(LocalDate, LocalDate) in the system zone.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
