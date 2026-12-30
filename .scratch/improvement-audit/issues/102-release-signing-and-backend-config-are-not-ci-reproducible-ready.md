# 102: Release signing and backend config are not CI/reproducible-ready

**Area:** Build, push, config & tooling  
**Severity:** Medium  
**Source:** audit `config M7`  
**Status:** needs-triage  
**Related:** 100 (config M5), 101 (config M6)

## Problem
keyAlias = "upload" is hardcoded without a KEY_ALIAS override; storeFile defaults to a non-existent my-upload-key.jks; release fails without KEYSTORE_PATH/STORE_PASSWORD/KEY_PASSWORD. versionCode = 1 / versionName = "1.0". The google-services plugin is applied only if the gitignored google-services.json exists, so a release can silently ship with push disabled. .env falls back to http://10.0.2.2:54321 and placeholder anon key while release disables cleartext.

## Evidence
- `app/build.gradle.kts:13-15,25-26,32-39,95-98`
- `.env.example:4-5`
- `app/src/main/java/com/bunch/data/remote/SupabaseClientProvider.kt:17-23`

## Impact
Release builds can be unsigned, push-less, or pointed at a local HTTP endpoint that cannot work.

## Recommended fix
Add KEY_ALIAS env support, assert required signing env vars and google-services.json in a release prebuild task/CI, validate SUPABASE_URL starts with https:// for release, and automate versionCode bumping.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).
