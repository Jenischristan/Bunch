# Quick start

Run Bunch end to end on your machine: local Supabase stack, the app on an emulator or device, and a real account you created yourself.

1. Install [Docker](https://docs.docker.com/get-docker/) and the [Supabase CLI](https://supabase.com/docs/guides/cli/getting-started).
2. From the repo root, start the local stack and apply every migration:

   ```bash
   supabase start
   supabase db reset   # applies all migrations; seed.sql contains no data
   ```

3. Create `.env` from `.env.example` and fill in `SUPABASE_URL` and `SUPABASE_ANON_KEY`. From an Android emulator use `10.0.2.2`; from a physical device on the same network use the host machine's LAN IP. Debug builds permit cleartext HTTP; release builds keep cleartext disabled.
4. Build and run the debug APK:

   ```bash
   ./gradlew assembleDebug
   ```

5. Sign up in the app with a phone number and password. No SMS is sent — the local auth provider accepts any number. The `on_auth_user_created` trigger creates your profile, settings row, recovery-code salt/hash and a `This phone` device entry.

You now have a working app with an empty contact list and empty chat list — there is no seed or demo data. Concepts are introduced in [Learn](learn.md), and the exports behind what you just ran are catalogued in the [Reference](reference.md). To test your setup, see the [Verification guide](guides/verification.md).
