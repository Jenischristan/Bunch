# Push notifications

Bunch uses Firebase Cloud Messaging (FCM) for Android push notifications, with mute
decisions enforced both on the server and in the app.

## How it works

1. On sign-in, `BunchMessagingService` fetches the FCM registration token and stores it on the
   signed-in device through the `update_push_token` RPC (`public.user_devices.fcm_token`).
   `onNewToken` refreshes it whenever Firebase rotates the token.
2. Inserting a message fires `messages_queue_push_notifications`, which calls
   `public.push_recipients_for_message(message_id)`. It excludes the sender and enforces:
   - `chat_members.is_muted` (per direct chat **and** per group)
   - `user_settings.notifications` (global switch)
   - hidden/cleared chats, blocked senders, and devices without a token
3. Eligible deliveries are written to `public.push_notification_jobs`. The
   `send-push` Edge Function drains pending jobs through FCM HTTP v1, marks them sent/failed,
   and clears unregistered tokens.
4. Tapping a notification opens the chat via `bunch://chat?bunch_chat_id=...`.
   The app also suppresses notifications for the chat currently open, muted chats/groups
   (cached in local prefs), when the global switch is off, and when Android's notification
   permission is denied.

## Enabling live FCM

The app compiles and runs without Firebase config (using local notification rendering only).
To deliver live pushes:

1. Create a Firebase project, add an Android app with `com.bunch.messenger` (and
   `com.bunch.messenger.alt` for the second debug build), and download `google-services.json`
   into `app/google-services.json` (gitignored).
2. Generate a Firebase service account JSON (Firebase console → Project settings → Service
   accounts → Generate new private key).
   - **Local:** put it in `supabase/.env` (gitignored) as a single-line dotenv value:
     `FCM_SERVICE_ACCOUNT_JSON='<json>'`, then run:
     ```bash
     supabase functions serve send-push --no-verify-jwt --env-file supabase/.env
     ```
   - **Supabase Cloud:** `supabase secrets set FCM_SERVICE_ACCOUNT_JSON="$(cat service-account.json)"`
     and `supabase functions deploy send-push`.

3. The `push_jobs_dispatch` trigger automatically calls `send-push` via `pg_net` whenever
   jobs are queued (`http://kong:8000/functions/v1/send-push` locally; on Cloud set
   `app.settings.functions_url` and `app.settings.service_role_key` if JWT verification is on).
   You can also invoke `POST /functions/v1/send-push` manually to drain pending jobs.

## Testing

```bash
./gradlew testDebugUnitTest --tests 'com.example.push.*'   # policy, channels, service
BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest --tests 'com.example.data.remote.SupabasePushIntegrationTest'
```

The integration test creates temporary accounts and verifies direct/group mute, unmute,
sender exclusion and the global switch against the outbox table.

### Trigger a test notification without FCM credentials

Debug builds include an exported `BunchPushDebugReceiver` that runs the real
`PushPolicy` + `AndroidPushNotifier` path:

```bash
adb shell 'am broadcast -a com.bunch.messenger.DEBUG_PUSH \
  -n com.bunch.messenger/com.example.push.BunchPushDebugReceiver \
  --es chat_id test-chat --es sender_name "Ada Lovelace" --es body "Hello from Bunch"'
```

It respects muted chats/groups, the global switch, the currently open chat and the system
notification permission, so you can verify mute/unmute visually on a device.
