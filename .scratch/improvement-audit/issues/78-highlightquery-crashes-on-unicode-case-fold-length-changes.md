# 78: highlightQuery crashes on Unicode case-fold length changes

**Area:** Android UI & ViewModel  
**Severity:** Medium  
**Source:** audit `ui M2`  
**Status:** needs-triage  

## Problem
The code computes lowerText = text.lowercase() and lowerQ = query.lowercase(), then applies addStyle(start = idx, end = idx + lowerQ.length) to an AnnotatedString built from the original text. Characters like İ (U+0130 -> 'i̇', 2 chars) produce offsets beyond text.length.

## Evidence
- `app/src/main/java/com/bunch/ui/screens/ChatMessageRow.kt:577-598`

## Impact
IndexOutOfBoundsException when searching chat messages containing certain Unicode characters.

## Recommended fix
Use Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(text) and take match.range.first / last + 1 directly from the original string.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
