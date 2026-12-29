# Domain seam over the Workspace

Status: ready-for-agent
Label: ready-for-agent

## Problem Statement

The 47-method `BunchBackend` interface is a transport contract rather than a domain seam. Its interface is nearly as wide as its implementation: most methods are one-line PostgREST or RPC pass-throughs, and it leaks Supabase `PostgresAction`, `kotlinx.serialization` JSON types, request DTOs and a CoroutineScope into the UI tier. Understanding a feature such as Realtime message delivery requires bouncing between the ViewModel, the remote adapter, a decoder and the Workspace reconciliation module. Transport-level changes ripple across 84 main call sites and 183 test call sites, and Realtime wiring can only be tested by constructing Supabase-specific actions.

## Solution

Replace `BunchBackend` outright with `WorkspaceGateway`, a small domain seam in the Workspace module. The gateway exposes a handful of coarse domain operations, a sealed `WorkspaceCommand` vocabulary for mutations, a `WorkspaceSnapshot` for the signed-in account, and a typed `Flow<WorkspaceEvent>` stream for Realtime and refresh results. All Supabase RPC names, JSON column maps, DTOs, signed-URL handling and `PostgresAction` decoding move behind the seam into `SupabaseWorkspaceAdapter`; `InMemoryWorkspaceAdapter` becomes the second adapter used by UI tests. The Workspace module owns its snapshot type and has no dependency on the remote transport package.

## User Stories

1. As a signed-in user, I want my Workspace (Chats, Messages, contacts, blocked names, devices and settings) to sync from the server, so that I see my account on this device.
2. As a signed-in user, I want Realtime Messages to appear in the open Chat immediately, so that I do not wait for a full refresh.
3. As a signed-in user, I want new Messages in other Chats to raise the unread count, so that I notice them.
4. As a signed-in user, I want a Delivery receipt sent when I view an incoming Message in the open Chat, so that its sender sees it was read.
5. As a signed-in user, I want a Delivery receipt sent when the app receives a Message for another Chat, so that its sender sees it was delivered.
6. As a signed-in user, I want Presence and last-seen information shown for other people, so that I know when they are active in Bunch.
7. As a user signing up, I want my phone number registered and normalized before sign-up, so that authentication succeeds consistently.
8. As a user signing up, I want a recovery code generated and redeemable, so that I can reset my password.
9. As a returning user, I want my persisted session awaited and refreshed at startup, so that I am signed back in automatically.
10. As a user whose device session was revoked, I want to be signed out locally, so that my account is not left half-connected.
11. As a user signing out, I want my Presence cleared before the session ends, so that I do not appear online after leaving.
12. As a user changing my password, phone number or username, I want those account changes persisted, so that they survive a restart.
13. As a user deleting my account, I want the account deleted and the local session cleared, so that no server or local data remains.
14. As a user editing my profile, I want avatar uploads and profile fields persisted, so that other people see my updated details.
15. As a user changing settings, I want settings written to the server except for device-local Theme and AppLock choices, so that preferences sync without overwriting this device's appearance.
16. As a user blocking someone, I want the blocked-name list replaced consistently, so that my block list matches the server.
17. As a user managing Contacts, I want to look up a profile, save a contact and update a contact's display name, so that I can reach people by name.
18. As a user managing devices, I want to see my registered devices and remove one, so that I can revoke access from another installation.
19. As a user in a group, I want to create a group, add and remove members, change member admin rights and edit group details, so that I can manage the group.
20. As a user in a direct Chat, I want to create a direct Chat with another person or myself, so that I can message them.
21. As a user reading Chats, I want to mark a Chat read, mark all Chats read or mark a Chat unread, so that unread counts reflect what I have read.
22. As a user pinning, favouriting or muting a Chat, I want those preferences persisted, so that they survive a Workspace refresh.
23. As a user composing a Message, I want text, files, polls and shared contacts sent with their attachments uploaded, so that recipients see the complete Message.
24. As a user who is offline, I want composed Messages queued as Pending sends and flushed in order once online, so that nothing is lost.
25. As a user reacting to a Message, I want my reaction added or removed, so that the reaction count updates for everyone.
26. As a user voting in a poll, I want my vote recorded, so that poll results update.
27. As a user pinning a Message, I want only one pinned Message per Chat, so that pins stay authoritative.
28. As a user deleting a Message, I want to delete it for me or for everyone, so that it becomes a Tombstone with the deleted placeholder across refreshes.
29. As a user reporting, giving feedback or contacting support, I want my message written to the Support thread, so that the Bunch team receives it.
30. As a user receiving a new sign-in alert, I want a toast notifying me, so that I can check my devices.
31. As a developer, I want Realtime payloads decoded inside the remote adapter, so that no Supabase types leak into the UI tier.
32. As a developer, I want UI tests to drive the gateway with typed events and commands, so that Realtime wiring is tested without a live server.
33. As a developer, I want the integration test to keep exercising the concrete Supabase adapter directly, so that RLS, RPCs, Storage and Realtime are still verified against Postgres.
34. As a developer, I want the Workspace module to own its snapshot type, so that its dependency direction is clean.

## Implementation Decisions

- ADR-0001 governs this change: `WorkspaceGateway` is the single domain seam over the Workspace; `SupabaseWorkspaceAdapter` and `InMemoryWorkspaceAdapter` are its two adapters. `BunchBackend` is deleted, not layered.
- `WorkspaceGateway` lives in the Workspace module and has a small interface: session bootstrap/validation, one synchronous Workspace sync returning the snapshot and Support thread history, command submission, and an event observation method returning a typed `Flow<WorkspaceEvent>`.
- Mutations are expressed through a sealed `WorkspaceCommand` hierarchy grouped by domain concept (authentication, profile and settings, Contacts and devices, Chat preferences and membership, Messages and reactions, Support thread), with coarse domain fields rather than RPC or JSON payloads. The interface does not enumerate 47 command variants.
- `WorkspaceSnapshot` moves into the Workspace module, replacing `RemoteWorkspace`. The remote mapping module produces `WorkspaceSnapshot`; the Workspace module imports nothing from the remote transport package.
- Realtime decoding of Supabase actions into `WorkspaceEvent` (including the new-device-login security alert) happens entirely inside the remote adapter. `WorkspaceEvent` is the only event type crossing the seam; `PostgresAction` does not.
- Coarse gateway methods and the adapter hide PostgREST table names, RPC names, JSON column maps, attachment signed URLs, bucket names and DTO construction. `WorkspaceCommand` submission returns domain results where a caller needs one (for example profile lookup or username availability).
- Composition root remains the existing Supabase client provider, which constructs `SupabaseWorkspaceAdapter`. The ViewModel receives the gateway through injection; its public UI-facing interface stays stable.
- Existing device-local preferences (Theme override, AppLock PIN and timeout, recently picked files, DeviceKey) stay local and continue to override server-provided appearance values.
- `SUPABASE_SETUP.md` architecture notes are updated to match ADR-0001 and the current file layout.

## Testing Decisions

- A good test exercises observable behaviour across a module's interface: gateway commands and emitted `WorkspaceEvent`s produce the expected `BunchUiState` and adapter calls, without asserting on private handlers or JSON encoding details.
- The single UI-facing seam is `WorkspaceGateway`. UI tests and ViewModel tests cross it via `InMemoryWorkspaceAdapter`, which allows deterministic emission of `WorkspaceEvent`s instead of constructing Supabase actions.
- Unit tests cover Realtime fast-path application, receipts, Support thread unread deltas and security-alert toasts through the gateway seam.
- Adapter-level unit tests cover decoding of Supabase Realtime actions into `WorkspaceEvent`s inside the remote package.
- `SupabaseIntegrationTest` remains a contract test of the concrete `SupabaseWorkspaceAdapter` against a local Postgres stack, preserving its assertions on RLS, RPCs, Realtime, Storage and Support persistence.
- Prior art: `WorkspaceReconcilerTest` (pure reconciliation interface), `BunchViewModelTest` (in-memory adapter through the ViewModel's public state), `RealtimeWorkspaceDecoderTest` (adapter decoding), `SupabaseIntegrationTest` (live adapter contract).

## Out of Scope

- Changing server schema, RLS policies or Supabase RPC names.
- Reworking device-local storage, AppLock PIN state machine or Theme resolution beyond the device-local override already applied during sync.
- Splitting the sync coordinator or navigation route stack (separate architecture candidates).
- Adding push notifications or background sync.

## Further Notes

- 84 main call sites across 8 ViewModel feature files and 183 test call sites currently speak `BunchBackend`, so migration should proceed in ordered slices (domain types and seam, remote adapter, in-memory adapter, ViewModel flows, tests) with the full unit suite green at each slice.
- The existing `WorkspaceReconciler` and `GLOSSARY.md` terms (Workspace, Chat, Message, Pending send, Tombstone, Support thread, DeviceKey, AppLock, Theme, Presence, Delivery receipt) are authoritative; tests and new modules should use them exactly.
