# Bunch

Bunch is a cosy, Lagoon-themed messaging app for chats, groups, favourites and plans, backed by a single signed-in account's server state and device-local preferences.

## Language

**Workspace**:
The complete projection of a signed-in account: its **Chat** list, **Messages**, contacts, blocked names, devices and settings.
_Avoid_: Account state, inbox

**Chat**:
A direct conversation with one person or yourself, a group, or the **Support thread** that holds the list of **Messages** and its summary.
_Avoid_: Conversation, thread (except **Support thread**)

**Message**:
One unit of content in a **Chat**, carrying its sender, delivery status, and optional attachment, poll or shared contact.
_Avoid_: Post, note

**Pending send**:
A **Message** composed locally that is waiting for server confirmation and is sent in order once the connection is available.
_Avoid_: Outbox item

**Tombstone**:
The local record that a **Message** was deleted, so its placeholder stays visible across **Workspace** refreshes.
_Avoid_: Deleted placeholder

**Support thread**:
The **Chat** with Bunch used for support, feedback, reports and sign-in alerts.
_Avoid_: Bot chat, help chat

**DeviceKey**:
The per-install identity that distinguishes two installations signed in to the same account.
_Avoid_: Device ID

**AppLock**:
The device-local PIN gate that locks the **Workspace** after the chosen timeout.
_Avoid_: Passcode screen

**Theme**:
The resolved light or dark appearance, color scheme and doodle style chosen on this device.
_Avoid_: Appearance mode, skin

**Presence**:
Whether a person is currently active in Bunch, together with when they were last seen.
_Avoid_: Online status

**Delivery receipt**:
The delivery state of a **Message** as it progresses from pending to sent, delivered and read.
_Avoid_: Tick, read receipt
