# 96: Empty ProGuard/R8 rules with isMinifyEnabled = true and no release verification

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M1`  
**Status:** needs-triage  
**Related:** 101 (config M6), 102 (config M7)

## Problem
proguard-rules.pro is the unmodified template while release enables R8; there are no rules for SourceFile/LineNumberTable, generic Signature, annotations for kotlinx.serialization/Ktor/Supabase serializers, and no mapping.txt or release APK exists.

## Evidence
- `app/proguard-rules.pro:1-21`
- `app/build.gradle.kts:50-53`

## Impact
Release builds are unverified and risk reflection/serialization breakage and unusable stack traces.

## Recommended fix
Add -keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*,SourceFile,LineNumberTable and -renamesourcefileattribute SourceFile plus required library consumer rules; run assembleRelease, smoke-test a signed APK, and archive/upload mapping.txt.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
