# 104: Debug cleartext is global; the intended restricted network security config is dead code

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L1`  
**Status:** needs-triage  

## Problem
Debug manifest sets usesCleartextTraffic="true" for all hosts while debug/res/xml/network_security_config.xml (commented as local Supabase only) is never referenced.

## Evidence
- `app/src/debug/AndroidManifest.xml:4`
- `app/src/debug/res/xml/network_security_config.xml:1-10`
- `app/build/reports/lint-results-debug.txt:237-248,300-301`

## Impact
Unnecessary cleartext exposure in debug builds and a misleading unused config file.

## Recommended fix
Remove usesCleartextTraffic and set android:networkSecurityConfig="@xml/network_security_config" on the debug <application>, scoping cleartext to local/emulator domains and IPs.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
