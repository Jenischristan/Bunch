## Agent skills

### Issue tracker

Issues and specs live as local markdown files under `.scratch/`. See `docs/agents/issue-tracker.md`.

### Triage labels

Five canonical triage roles (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `GLOSSARY.md` and `docs/adr/`. See `docs/agents/domain.md`.

### Testing

No DI framework: tests use the `WorkspaceGateway` seam with `InMemoryWorkspaceAdapter` (`app/src/test/java/com/example/fake/`) — fake-first, no mocking framework. Unit, Robolectric UI and Compose behavior tests run via `./gradlew testDebugUnitTest`. Integration tests against a real local Supabase stack are opt-in: `BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest --tests 'com.example.data.remote.SupabaseIntegrationTest'`. Instrumented Compose tests live in `app/src/androidTest` (`./gradlew connectedDebugAndroidTest`). Code coverage over unit tests: `./gradlew jacocoTestReport` → `app/build/reports/jacoco/jacocoTestReport/`. Full analysis: `docs/testing-analysis.md`.
