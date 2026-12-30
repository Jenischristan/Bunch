# Reference

One entry per public export of the Workspace domain, plus the migration inventory. Every other page links here instead of restating these facts.

## `com.example.workspace` — the domain seam

### WorkspaceGateway {#workspacegateway}

The single domain seam over the signed-in **Workspace** (§1 of [Learn](learn.md#1-workspace)). Eight members:

| Member | What it does |
| --- | --- |
| `awaitSession()` | Resolves to the current user id, or null if signed out. |
| `currentUserId()` | Synchronous view of the signed-in user id. |
| `isSessionValid()` | Whether the stored auth session still works. |
| `syncWorkspace(deviceKey)` | Pulls the newest `MESSAGES_PAGE_SIZE` (50) messages per chat plus workspace metadata; returns [`WorkspaceSyncResult`](#result-types). |
| `loadOlderMessages(chatId, before, userIdToName, limit)` | Loads the next older keyset page for one chat; returns a `MessagePage(messages, hasMore)`. |
| `loadSupportHistory()` | Newest 1,000 rows of the **Support thread**. |
| `submit(command)` | Applies one [`WorkspaceCommand`](#workspacecommand); returns [`WorkspaceResult`](#workspaceresult) only when the caller needs a value back. |
| `observeEvents(nameMap)` | The [`WorkspaceEvent`](#workspaceevent) stream; takes a resolver so Realtime events arrive already named. |

### WorkspaceCommand {#workspacecommand}

The typed vocabulary of everything that can cross the seam — no RPC, JSON or DTO types. Six groups:

- `Authenticate(action)` — `SignUp`, `SignIn`, `SignOut`, `Recover`, `RotateRecoveryCode`, `ChangePassword`, `ChangePhone`, `DeleteAccount`.
- `Lookup(action)` — `PhoneRegistered`, `UsernameAvailable`, `Profile`.
- `ManageAccount(action)` — profile fields, settings, blocked names, presence, device registration/removal, contact save/rename/delete.
- `ManageChat(action)` — read-state marking, per-chat preferences (`ChatPreferences`), create direct/group, add/remove members, admin, chat details.
- `ManageMessage(action)` — `Send`, `SendSupport`, `Delete` (with `DeleteScope`), `React`, `VotePoll`, `Pin`.
- `UploadAvatar(bytes, mimeType)`.

### WorkspaceEvent {#workspaceevent}

Everything that can change the **Workspace**, without transport types: `SnapshotLoaded`, `IncomingMessage`, `MessageStatusChanged`, `SupportHistoryLoaded`, `LocalMessageSent`, `CancelLocalMessage`, `DeleteLocalMessage`, `SendSettled`, `RefreshRequested`, `SecurityAlert`, `QueueCleared`, `SignedOut`.

### WorkspaceSnapshot {#workspacesnapshot}

Everything the UI needs to render the signed-in account: profile fields, chats, person info, usernames, contacts, blocked names, devices and settings.

### WorkspaceState / WorkspaceReconciler / Reconciliation {#workspacereconciler}

`WorkspaceReconciler.reconcile(state, event) → Reconciliation` is the single owner of derived state: chat summaries, day headers, **Tombstones**, **Pending send** projection, unread counts and support-thread effects. It is a pure JVM module — no Android or transport dependency — and returns the new `WorkspaceState` plus side-effect `WorkspaceEffect`s (`Toast`, `Receipt`, `RefreshWorkspace`) for its caller to perform.

### Result types {#workspaceresult}

- `WorkspaceResult` — `Text`, `Flag`, `ProfileLookup`; returned only by the rare `submit` calls that need a value back.
- `WorkspaceSyncResult` — the pulled `WorkspaceSnapshot` plus support history.
- `MESSAGES_PAGE_SIZE`, `MessageCursor`, `MessagePage` — per-chat history paging types, kept below PostgREST's `max_rows = 1000`.
- `Tombstone`, `PendingSend` — the local-only message records from [Learn](learn.md).

## Adapters

Two implementations of [`WorkspaceGateway`](#workspacegateway), the two halves of the seam [ADR-0001](adr/0001-domain-workspace-seam.md) describes:

### SupabaseWorkspaceAdapter {#supabaseworkspaceadapter}

The real adapter: maps Supabase rows and Realtime actions to `WorkspaceSnapshot`s and `WorkspaceEvent`s. All 47 RPCs, DTOs, JSON column maps, signed-URL handling and `PostgresAction` decoding live here, out of the UI tier. `SupabaseClientProvider.client` constructs it. Phone numbers normalize to E.164 for GoTrue and display-format in `profiles.phone`.

### InMemoryWorkspaceAdapter {#inmemoryworkspaceadapter}

The second adapter, used by UI tests and offline unit tests.

## Migrations

| Migration | Introduces |
| --- | --- |
| `20261225135614_init_bunch_schema.sql` | Base tables, RLS, `private` helpers, RPCs, triggers, storage buckets/policies, Realtime publication. |
| `20261226123000_link_contacts_to_profiles.sql` | Links contacts saved by username/phone to real profiles. |
| `20261226123500_enforce_privacy_settings.sql` | `public.visible_profiles`; masks `avatar_url`/`bio` per `photo_privacy`/`about_privacy`. |
| `20261226130000_remove_demo_data_and_wire_support.sql` | Removes demo data and the fake support bot; adds `public.support_messages`. |
| `20261227000000_delivery_devices_deleted_messages.sql` | Per-recipient deleted messages, self-chats, device registration with new-login warnings, delivery receipts, presence cleanup. |
| `20261227010000_fix_ticks_presence_devices_and_support.sql` | Real device removal with session revocation, self-chat read receipts, sign-in alerts, symmetric chat presence. |
| `20261228000000_group_system_messages.sql` | Group create/add/remove notices as `system` messages. |

`supabase/seed.sql` is intentionally empty — accounts and data come only from real sign-ups.
