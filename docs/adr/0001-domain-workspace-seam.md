# Domain seam over the Workspace

The UI reaches the server through `WorkspaceGateway`, a small domain interface in `com.example.workspace` carrying `WorkspaceSnapshot`, typed `WorkspaceCommand` mutations and a `Flow<WorkspaceEvent>` stream; all 47 Supabase RPCs, DTOs, JSON column maps and `PostgresAction` decoding live inside `SupabaseWorkspaceAdapter`, with `InMemoryWorkspaceAdapter` as the second adapter.

We chose this over keeping the 47-method `BunchBackend` transport interface because that interface was as wide as its implementation and leaked Realtime and PostgREST types into the UI tier, while two real adapters already justified a seam. `SupabaseIntegrationTest` continues to exercise the concrete adapter directly.
