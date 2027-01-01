# Learn

Bunch solves one problem: keep a messaging app's server state consistent across many chats and several devices, while keeping device-local preferences on the device. Read the concepts in the order below — each builds on the ones before it. Definitions (including what *not* to call each term) live in [`GLOSSARY.md`](../GLOSSARY.md); this page explains why each concept exists.

## 1. Workspace

Everything the signed-in account can see: its **Chat** list, **Messages**, contacts, blocked names, devices and settings — one projection, one place. The alternative would have been scattered per-feature state, which is what the 47-method `BunchBackend` transport interface made inevitable.

The **Workspace** is served through [`WorkspaceGateway`](reference.md#workspacegateway), a small domain seam: the UI submits typed [`WorkspaceCommand`](reference.md#workspacecommand)s and receives a [`WorkspaceEvent`](reference.md#workspaceevent) stream. All transport details — RPC names, JSON columns, DTOs, signed URLs and Realtime decoding — sit behind the seam in adapters. [ADR-0001](adr/0001-domain-workspace-seam.md) records why.

## 2. Chat

One **Message** list, either a direct conversation with one person or yourself, a group, or the **Support thread**. A **Chat** holds messages plus per-account preferences (pinned, favourite, hidden, muted, cleared-at) that live under the account, not the chat itself.

## 3. Message

One unit of content in a **Chat**: sender, delivery status, optional attachment, poll or shared contact. Deletion is scoped per message (`FOR_EVERYONE`, `FOR_ME`, `SUPPORT`).

## 4. Delivery receipt

Every **Message** progresses through delivery states — pending → sent → delivered → read — as receipts arrive from the server and other devices.

## 5. Pending send

A locally composed **Message** that awaits server confirmation. It is sent in order once the connection is available, so the UI stays responsive offline. A pending send that fails can be cancelled; one that settles moves the message to its final delivery-receipt state.

## 6. Tombstone

The local record that a **Message** was deleted. The placeholder stays visible across **Workspace** refreshes instead of silently reappearing from the server.

## 7. Support thread

The **Chat** with Bunch itself, used for support, feedback, reports and sign-in alerts. "Contact us", "Send feedback" and "Report" all write real user-owned rows — there is no bot.

## 8. Presence

Whether a person is currently active, with when they were last seen. Presence is symmetric in direct chats and cleaned up on sign-out.

## 9. DeviceKey

The per-install identity that distinguishes two installations signed in to the same account. Devices register on install, warn on new logins, and are removed with session revocation.

## 10. Device-local state

**AppLock** and **Theme** never cross the seam — they stay on the device, alongside recently picked files and a read-only cache of the last synced Workspace so chats remain readable when the server is unreachable. Everything else is server state.

---

The [Reference](reference.md) lists every public export, and the [Verification guide](guides/verification.md) shows how the concepts are exercised against real Postgres.
