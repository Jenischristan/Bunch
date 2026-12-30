# 91: Supabase auth session tokens are included in Android Auto Backup / device transfer

**Area:** Build, push, config & tooling  
**Severity:** High  
**Source:** audit `config H1`  
**Status:** needs-triage  
**Related:** 61 (data A4), 57 (data L4)

## Problem
allowBackup="true" with backup_rules.xml and data_extraction_rules.xml excluding only bunch_lagoon_prefs.xml. SettingsSessionManager(Settings(), "bunch_supabase_session") writes the Supabase access/refresh session into com.russhwolf.settings' default prefs file named <packageName>_preferences.xml (com.bunch.messenger_preferences.xml or .alt variant), which is not excluded.

## Evidence
- `app/src/main/AndroidManifest.xml:10-12`
- `app/src/main/res/xml/backup_rules.xml:4-6`
- `app/src/main/res/xml/data_extraction_rules.xml:4-11`
- `app/src/main/java/com/bunch/data/remote/SupabaseClientProvider.kt:4,44-52`

## Impact
A cloud backup or device-to-device transfer carries a live authenticated session for the messaging account.

## Recommended fix
Add excludes for com.bunch.messenger_preferences.xml (and .alt variant if shipped) in both backup_rules.xml and both <cloud-backup>/<device-transfer> blocks of data_extraction_rules.xml, or set android:allowBackup="false" for a messaging app.

## Acceptance criteria
- [ ] Fix implemented and verified with a targeted test or manual check.
- [ ] `./gradlew lint testDebugUnitTest` remains green (where applicable).

Completed: Fixed: backup_rules.xml and data_extraction_rules.xml exclude the Supabase session prefs files for both base and .alt application IDs. Verified with BackupRulesTest.
