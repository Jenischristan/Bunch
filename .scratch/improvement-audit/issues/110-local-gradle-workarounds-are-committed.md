# 110: Local Gradle workarounds are committed

**Area:** Build, push, config & tooling  
**Severity:** Low  
**Source:** audit `config L7`  
**Status:** needs-triage  

## Problem
gradle.properties sets kotlin.compiler.execution.strategy=in-process and org.gradle.workers.max=4 to work around a local daemon connection error, with -Xmx4g on line 9.

## Evidence
- `gradle.properties:9,20-26`

## Impact
In CI these settings serialize Kotlin compilation and increase daemon memory pressure.

## Recommended fix
Move such workarounds to developer-local ~/.gradle/gradle.properties and keep CI on the default Kotlin daemon strategy.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
