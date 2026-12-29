# Testing setup analysis

Analysis of the existing testing setup, per the testing-setup skill.

## 1. Dependency Injection

**None.** No Hilt, Koin, Dagger or Anvil anywhere (`grep -ri "hilt|koin|kapt|ksp"` finds zero hits). `BunchViewModel` is instantiated via the default `viewModel()` factory in `MainActivity.kt:71`; testability is achieved through the hand-written `InMemoryWorkspaceAdapter` fake (`app/src/test/java/com/example/fake/`), which implements the same `WorkspaceGateway` seam as the real adapter.

## 2. Unit testing framework

**JUnit 4** (`junit 4.13.2`) for local tests; `androidx-junit` 1.3.0 for instrumented.

## 3. Mocking framework

**None.** No Mockito or MockK. The project follows a strict fake-first pattern: every dependency that matters crosses a hand-written interface (`WorkspaceGateway`), and both a real (`SupabaseWorkspaceAdapter`) and a test (`InMemoryWorkspaceAdapter`) adapter already exist — ADR-0001's seam exists partly to make this possible.

## 4. Robolectric 4.16.1

Used for **two** of the three uses:

| Use | Applies? | Evidence |
| --- | --- | --- |
| Platform fakes in unit tests | Yes | `BunchViewModelTest`, `BunchDataAndFormattingTest` run with `@RunWith(RobolectricTestRunner)` |
| Compose behavior UI tests without a device | Yes | `ChatUiBehaviorTest` runs `createComposeRule()` under Robolectric (`@Config(sdk = [36])`), manually idling the main looper |
| Screenshot testing (Roborazzi) | No | No Roborazzi dependency |

## 5. UI toolkit

**100% Jetpack Compose.** Material 3 via the Compose BOM; no XML layouts, no Views. Kotlin 2.4.21 with the Compose compiler plugin.

## 6. Behavior UI tests

**Compose tests** (`androidx.compose.ui:ui-test-junit4`), present in *both* sourcesets:
- `test` — the real ones: `ChatUiBehaviorTest` (6 tests) run locally via Robolectric, seeding `InMemoryWorkspaceAdapter` through the real `BunchViewModel`.
- `androidTest` — wired up but only the template `ExampleInstrumentedTest` (1 test).

No Espresso (no Views to wrap; `espresso-core` is declared in androidTest but unused).

## 7. Screenshot tests

**None.** No Dropshots, Roborazzi, Paparazzi, or Compose Preview Screenshot Testing tool.

## 8. End-to-end tests

**None** beyond the template instrumented test.

## 9. Integration tests (project-specific)

`SupabaseIntegrationTest` (4 tests) lives in the **local** `test` sourceset but runs against a real, locally started Supabase stack (auth, RLS, RPCs, Realtime, Storage, support persistence), gated behind the `BUNCH_INTEGRATION=true` environment variable so it is skipped in normal unit runs. Temporary accounts it creates are removed at the end.

## Current test inventory

| File | Tests | Type |
| --- | --- | --- |
| `ui/BunchViewModelTest.kt` | 18 | Unit (Robolectric) |
| `workspace/WorkspaceReconcilerTest.kt` | 8 | Unit (pure JVM) |
| `ui/ChatUiBehaviorTest.kt` | 6 | Compose behavior (Robolectric) |
| `data/remote/RemoteWorkspaceMapperTest.kt` | 5 | Unit (mapping) |
| `data/remote/RealtimeWorkspaceDecoderTest.kt` | 4 | Unit (decoding) |
| `data/BunchDataAndFormattingTest.kt` | 4 | Unit (formatting) |
| `data/remote/SupabaseIntegrationTest.kt` | 4 | Integration (opt-in, real stack) |
| `ExampleUnitTest` / `ExampleRobolectricTest` / `ExampleInstrumentedTest` | — | Templates |

## Commands

```bash
./gradlew testDebugUnitTest assembleDebug                      # all unit + UI (Robolectric) tests
BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest \
  --tests 'com.example.data.remote.SupabaseIntegrationTest'    # integration vs local Supabase
./gradlew connectedDebugAndroidTest                            # instrumented (currently template only)
```

## Gaps vs. the skill's target

1. **No DI framework** — the skill installs one (Hilt for single-platform apps). Here the `WorkspaceGateway` seam plus a single `viewModel()` call does the job with zero ceremony; adding Hilt is a large change for little gain. Recommend deciding explicitly rather than defaulting to install.
2. **No screenshot tests** — Compose Preview Screenshot Testing with AGP test suites is available (AGP is 9.1.1, test suites need 9.5.0-alpha03+, so the legacy standalone plugin path would apply — deprecated).
3. **No JaCoCo coverage**.
4. **androidTest sourceset is effectively empty** — compose test deps are declared but unused there.
5. **No navigation-specific suite** — back handling and deep links aren't covered (the app is largely single-activity tab shell, so surface is small).
