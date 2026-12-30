# 100: Outdated dependencies and resolved coroutines version conflict

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M5`  
**Status:** needs-triage  

## Problem
Lint reports newer stable versions (Gradle 9.3.1->9.9.4, AGP 9.1.1->9.5.3, Kotlin 2.4.21->2.5.0, Compose BOM 2026.06.01->2026.12.00, core-ktx 1.18.0->1.20.0, Lifecycle 2.8.7->2.11.1, activity-compose 1.10.1->1.13.1, google-services 4.4.4->4.6.0, Ktor 3.6.0->3.6.3, serialization-json 1.11.0->1.13.0, coroutines 1.10.2->1.11.0, Robolectric 4.16.1->4.18.1, test core/runner->1.7.0). Firebase BOM 35.3.0 already forces coroutines 1.11.0 onto the runtime classpath despite the declared 1.10.2. No CVE confirmed for resolved versions.

## Evidence
- `gradle/libs.versions.toml:2-26`
- `gradle/wrapper/gradle-wrapper.properties:3`
- `app/build/reports/lint-results-debug.txt:113-185`

## Impact
Version drift, unpatched-exposure risk and a declared-vs-resolved dependency mismatch.

## Recommended fix
Align kotlinx-coroutines to 1.11.0, bump BOMs/AGP/Gradle/Kotlin in a tested upgrade, and add Renovate or ./gradlew dependencyUpdates plus a vulnerability scanner to CI.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
