# 92: Lint error: ImageDecoderDecoder.Factory() requires API 28 with minSdk 24

**Area:** Build, push, config & tooling  
**Severity:** High  
**Source:** audit `config H2a`  
**Status:** needs-triage  

## Problem
MainActivity.onCreate constructs ImageDecoderDecoder.Factory() unconditionally in the Coil ImageLoader; ImageDecoder is API 28+, so decoding an animated image on API 24-27 crashes. lintVitalRelease fails.

## Evidence
- `app/src/main/java/com/bunch/MainActivity.kt:72-83,76`
- `app/build.gradle.kts:23`
- `app/build/reports/lint-results-debug.txt:620`

## Impact
Crash on Android 7.0-8.0 when loading animated images; release build blocked by lint.

## Recommended fix
if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory()).

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: ImageDecoderDecoder.Factory() is added only on API 28+ (Build.VERSION_CODES.P). Verified by lint (0 errors).
