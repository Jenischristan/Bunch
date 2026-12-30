# Improvement audit — full findings index

**Status:** needs-triage

This feature directory contains one issue file per finding from the full
architecture, design, bug and tooling audit of the Bunch repository, following
`docs/agents/issue-tracker.md`. Every issue is triaged as `needs-triage` so the
maintainer can choose priorities and convert tickets to `ready-for-agent` or
`ready-for-human`.

Baseline (before P0 fixes): `./gradlew testDebugUnitTest` passed (74 tests);
`./gradlew lint` reported 3 errors and 118 warnings. After the P0 fixes below:
88 tests pass and lint reports 0 errors.

Total findings: **110**.

## Index

| # | Severity | Area | Issue | Source |
| --- | --- | --- | --- | --- |
| 01 | Critical | Backend (SQL / RLS / Edge Function) | [Phone identity is never verified and change_my_phone self-confirms arbitrary numbers](issues/01-phone-identity-is-never-verified-and-change-my-phone-self-confirms-arbit.md) | `backend C1` |
| 02 | High | Backend (SQL / RLS / Edge Function) | [user_blocks check in push dispatch is dead SQL — blocked senders still trigger pushes](issues/02-user-blocks-check-in-push-dispatch-is-dead-sql-blocked-senders-still-tri.md) | `backend H1` |
| 03 | High | Backend (SQL / RLS / Edge Function) | [lookup_profile leaks phone and dob for arbitrary accounts with nondeterministic suffix matching](issues/03-lookup-profile-leaks-phone-and-dob-for-arbitrary-accounts-with-nondeterm.md) | `backend H2` |
| 04 | High | Backend (SQL / RLS / Edge Function) | ["My contacts" privacy is inverted — strangers can see protected fields by saving you as a contact](issues/04-my-contacts-privacy-is-inverted-strangers-can-see-protected-fields-by-sa.md) | `backend H3` |
| 05 | High | Backend (SQL / RLS / Edge Function) | [Unverified last_seen exposure — seen_privacy is never enforced](issues/05-unverified-last-seen-exposure-seen-privacy-is-never-enforced.md) | `backend H4` |
| 06 | High | Backend (SQL / RLS / Edge Function) | [Realtime publication leaks raw profiles.avatar_url and bio despite field-level masking](issues/06-realtime-publication-leaks-raw-profiles-avatar-url-and-bio-despite-field.md) | `backend H5` |
| 07 | High | Backend (SQL / RLS / Edge Function) | [Public avatars bucket ignores privacy settings and never removes replaced images](issues/07-public-avatars-bucket-ignores-privacy-settings-and-never-removes-replace.md) | `backend H6` |
| 08 | High | Backend (SQL / RLS / Edge Function) | [Any user can force a 1:1 chat with any other user, unlocking profile and presence visibility](issues/08-any-user-can-force-a-1-1-chat-with-any-other-user-unlocking-profile-and.md) | `backend H7` |
| 09 | High | Backend (SQL / RLS / Edge Function) | [Statement-level pg_net dispatch and non-atomic drain cause duplicate pushes, head-of-line blocking and unbounded retries](issues/09-statement-level-pg-net-dispatch-and-non-atomic-drain-cause-duplicate-pus.md) | `backend H8` |
| 10 | High | Backend (SQL / RLS / Edge Function) | [Unbounded global UPDATE of messages on every update_presence(true) and mark_all_chats_read](issues/10-unbounded-global-update-of-messages-on-every-update-presence-true-and-ma.md) | `backend H9` |
| 11 | High | Backend (SQL / RLS / Edge Function) | [visible_profiles_for_me() scans the entire profiles table with per-row SECURITY DEFINER calls](issues/11-visible-profiles-for-me-scans-the-entire-profiles-table-with-per-row-sec.md) | `backend H10` |
| 12 | Medium | Backend (SQL / RLS / Edge Function) | [send-push Edge Function has no authentication or JWT verification](issues/12-send-push-edge-function-has-no-authentication-or-jwt-verification.md) | `backend M1` |
| 13 | Medium | Backend (SQL / RLS / Edge Function) | [Anonymous phone/username enumeration and unthrottled recovery-code redemption](issues/13-anonymous-phone-username-enumeration-and-unthrottled-recovery-code-redem.md) | `backend M2` |
| 14 | Medium | Backend (SQL / RLS / Edge Function) | [Weak recovery-code hashing with predictable phone-derived salt](issues/14-weak-recovery-code-hashing-with-predictable-phone-derived-salt.md) | `backend M3` |
| 15 | Medium | Backend (SQL / RLS / Edge Function) | [add_chat_members can turn a direct chat into a multi-member chat](issues/15-add-chat-members-can-turn-a-direct-chat-into-a-multi-member-chat.md) | `backend M4` |
| 16 | Medium | Backend (SQL / RLS / Edge Function) | [chat_members.last_read_at and messages.status are client-writable, allowing forged read receipts](issues/16-chat-members-last-read-at-and-messages-status-are-client-writable-allowi.md) | `backend M5` |
| 17 | Medium | Backend (SQL / RLS / Edge Function) | [toggle_pinned_message ignores cleared_at](issues/17-toggle-pinned-message-ignores-cleared-at.md) | `backend M6` |
| 18 | Medium | Backend (SQL / RLS / Edge Function) | [contacts backfill can link a contact to the wrong profile or abort the migration](issues/18-contacts-backfill-can-link-a-contact-to-the-wrong-profile-or-abort-the-m.md) | `backend M7` |
| 19 | Medium | Backend (SQL / RLS / Edge Function) | [Client-controlled signup metadata can spoof profiles.phone; concurrent username collisions fail signup](issues/19-client-controlled-signup-metadata-can-spoof-profiles-phone-concurrent-us.md) | `backend M8` |
| 20 | Medium | Backend (SQL / RLS / Edge Function) | [delete_my_account purges the user's messages for all participants and deletes unrelated empty chats](issues/20-delete-my-account-purges-the-user-s-messages-for-all-participants-and-de.md) | `backend M9` |
| 21 | Medium | Backend (SQL / RLS / Edge Function) | [Missing FK-cascade indexes on deleted_messages.message_id and push_notification_jobs.(chat_id, user_id)](issues/21-missing-fk-cascade-indexes-on-deleted-messages-message-id-and-push-notif.md) | `backend M10` |
| 22 | Medium | Backend (SQL / RLS / Edge Function) | [push_notification_jobs retains sent/failed rows forever](issues/22-push-notification-jobs-retains-sent-failed-rows-forever.md) | `backend M11` |
| 23 | Medium | Backend (SQL / RLS / Edge Function) | [push_notification_jobs unique key (message_id, device_key) omits user_id](issues/23-push-notification-jobs-unique-key-message-id-device-key-omits-user-id.md) | `backend M12` |
| 24 | Medium | Backend (SQL / RLS / Edge Function) | [No pg_net extension declaration and brittle GUC-based Cloud dispatch configuration](issues/24-no-pg-net-extension-declaration-and-brittle-guc-based-cloud-dispatch-con.md) | `backend M13` |
| 25 | Medium | Backend (SQL / RLS / Edge Function) | [user_settings columns have no CHECK constraints; messages.body and poll jsonb are unbounded](issues/25-user-settings-columns-have-no-check-constraints-messages-body-and-poll-j.md) | `backend M14` |
| 26 | Medium | Backend (SQL / RLS / Edge Function) | [max_rows = 1000 silently truncates unbounded workspace reads](issues/26-max-rows-1000-silently-truncates-unbounded-workspace-reads.md) | `backend M15` |
| 27 | Medium | Backend (SQL / RLS / Edge Function) | [send-push FCM OAuth token is not reused and failure aborts the whole batch](issues/27-send-push-fcm-oauth-token-is-not-reused-and-failure-aborts-the-whole-bat.md) | `backend M16` |
| 28 | Low | Backend (SQL / RLS / Edge Function) | [Push and quick-start docs contradict the current backend behavior](issues/28-push-and-quick-start-docs-contradict-the-current-backend-behavior.md) | `backend L1` |
| 29 | Low | Backend (SQL / RLS / Edge Function) | [Dead 'support' branches remain in push SQL](issues/29-dead-support-branches-remain-in-push-sql.md) | `backend L2` |
| 30 | Low | Backend (SQL / RLS / Edge Function) | [mark_chat_unread sets last_read_at = NULL when p_count exceeds message count](issues/30-mark-chat-unread-sets-last-read-at-null-when-p-count-exceeds-message-cou.md) | `backend L3` |
| 31 | Low | Backend (SQL / RLS / Edge Function) | [Incorrect comment about CREATE OR REPLACE resetting ACLs](issues/31-incorrect-comment-about-create-or-replace-resetting-acls.md) | `backend L4` |
| 32 | Low | Backend (SQL / RLS / Edge Function) | [dispatch_push_notifications and queue_push_notifications have no explicit REVOKE](issues/32-dispatch-push-notifications-and-queue-push-notifications-have-no-explici.md) | `backend L5` |
| 33 | Low | Backend (SQL / RLS / Edge Function) | [Redundant indexes duplicating primary key prefixes](issues/33-redundant-indexes-duplicating-primary-key-prefixes.md) | `backend L6` |
| 34 | Low | Backend (SQL / RLS / Edge Function) | [push_recipients_for_message uses 'Sent an attachment' fallback for any empty-body message](issues/34-push-recipients-for-message-uses-sent-an-attachment-fallback-for-any-emp.md) | `backend L7` |
| 35 | Low | Backend (SQL / RLS / Edge Function) | [private.* RLS helper functions are GRANTed EXECUTE to authenticated](issues/35-private-rls-helper-functions-are-granted-execute-to-authenticated.md) | `backend L8` |
| 36 | Low | Backend (SQL / RLS / Edge Function) | [send-push ignores req.method](issues/36-send-push-ignores-req-method.md) | `backend L9` |
| 37 | Low | Backend (SQL / RLS / Edge Function) | [chat-attachments bucket has allowed_mime_types = null](issues/37-chat-attachments-bucket-has-allowed-mime-types-null.md) | `backend L10` |
| 38 | High | Android data & workspace | [Unfiltered Realtime subscription causes full-workspace sync storms, swallows connection failures and has no reconnect replay](issues/38-unfiltered-realtime-subscription-causes-full-workspace-sync-storms-swall.md) | `data H1` |
| 39 | High | Android data & workspace | [workspace is mutated from multiple threads without synchronization](issues/39-workspace-is-mutated-from-multiple-threads-without-synchronization.md) | `data H2` |
| 40 | High | Android data & workspace | [Attachment signed-URL hydration is capped at 20 paths and missing on Realtime inserts](issues/40-attachment-signed-url-hydration-is-capped-at-20-paths-and-missing-on-rea.md) | `data H3` |
| 41 | High | Android data & workspace | [deleted_messages load failure silently returns an empty set](issues/41-deleted-messages-load-failure-silently-returns-an-empty-set.md) | `data H4` |
| 42 | High | Android data & workspace | [Support-history failures silently collapse the support/security chat](issues/42-support-history-failures-silently-collapse-the-support-security-chat.md) | `data H5` |
| 43 | Medium | Android data & workspace | [Tombstone reinsertion can move an old deleted message to the bottom of the chat](issues/43-tombstone-reinsertion-can-move-an-old-deleted-message-to-the-bottom-of-t.md) | `data M1` |
| 44 | Medium | Android data & workspace | [Seen support-message IDs capped at 200 while support history loads up to 1000](issues/44-seen-support-message-ids-capped-at-200-while-support-history-loads-up-to.md) | `data M2` |
| 45 | Medium | Android data & workspace | [Incoming messages get a 'Today' header from wall-clock time instead of created_at](issues/45-incoming-messages-get-a-today-header-from-wall-clock-time-instead-of-cre.md) | `data M3` |
| 46 | Medium | Android data & workspace | [Pagination applies cleared_at after limit and reports hasMore from hidden rows](issues/46-pagination-applies-cleared-at-after-limit-and-reports-hasmore-from-hidde.md) | `data M4` |
| 47 | Medium | Android data & workspace | [Chat ordering uses hidden/cleared messages; unread count is bounded by the loaded page](issues/47-chat-ordering-uses-hidden-cleared-messages-unread-count-is-bounded-by-th.md) | `data M5` |
| 48 | Medium | Android data & workspace | [observeEvents hardcodes activeChatId = null](issues/48-observeevents-hardcodes-activechatid-null.md) | `data M6` |
| 49 | Medium | Android data & workspace | [Unbounded reaction-query concurrency in loadWorkspace](issues/49-unbounded-reaction-query-concurrency-in-loadworkspace.md) | `data M7` |
| 50 | Medium | Android data & workspace | [loadSnapshot clears loadingOlderHistory, defeating the duplicate-load guard](issues/50-loadsnapshot-clears-loadingolderhistory-defeating-the-duplicate-load-gua.md) | `data M8` |
| 51 | Medium | Android data & workspace | [Every messages UPDATE emits a status change, causing unnecessary full refreshes](issues/51-every-messages-update-emits-a-status-change-causing-unnecessary-full-ref.md) | `data M9` |
| 52 | Medium | Android data & workspace | [Name-keyed maps collide and can target the wrong device](issues/52-name-keyed-maps-collide-and-can-target-the-wrong-device.md) | `data M10` |
| 53 | Medium | Android data & workspace | [pendingSends is never pruned when a chat disappears](issues/53-pendingsends-is-never-pruned-when-a-chat-disappears.md) | `data M11` |
| 54 | Low | Android data & workspace | [formatDateHeader is wrong across DST spring-forward and for future timestamps](issues/54-formatdateheader-is-wrong-across-dst-spring-forward-and-for-future-times.md) | `data L1` |
| 55 | Low | Android data & workspace | [Client-generated created_at on sent messages can corrupt ordering](issues/55-client-generated-created-at-on-sent-messages-can-corrupt-ordering.md) | `data L2` |
| 56 | Low | Android data & workspace | [toRemoteSettings sends domain fields that are intentionally device-local](issues/56-toremotesettings-sends-domain-fields-that-are-intentionally-device-local.md) | `data L3` |
| 57 | Low | Android data & workspace | [loadDeviceKey() performs blocking SharedPreferences commit() in ViewModel constructor](issues/57-loaddevicekey-performs-blocking-sharedpreferences-commit-in-viewmodel-co.md) | `data L4` |
| 58 | Architecture | Android data & workspace | [SupabaseWorkspaceAdapter is a god class with a leaky transport seam](issues/58-supabaseworkspaceadapter-is-a-god-class-with-a-leaky-transport-seam.md) | `data A1` |
| 59 | Architecture | Android data & workspace | [Duplicated snapshot/pagination mapping logic has already diverged](issues/59-duplicated-snapshot-pagination-mapping-logic-has-already-diverged.md) | `data A2` |
| 60 | Architecture | Android data & workspace | [Workspace state leaks past the seam and is mutated outside the reconciler](issues/60-workspace-state-leaks-past-the-seam-and-is-mutated-outside-the-reconcile.md) | `data A3` |
| 61 | Architecture | Android data & workspace | [BunchLocalStore mixes device preferences with account/protocol state](issues/61-bunchlocalstore-mixes-device-preferences-with-account-protocol-state.md) | `data A4` |
| 62 | Architecture | Android data & workspace | [Test coverage gap for adapter, pagination and Realtime behavior](issues/62-test-coverage-gap-for-adapter-pagination-and-realtime-behavior.md) | `data A5` |
| 63 | Critical | Android UI & ViewModel | [AppLock PIN is an unsalted, single-round SHA-256 with unlimited guesses](issues/63-applock-pin-is-an-unsalted-single-round-sha-256-with-unlimited-guesses.md) | `ui C1` |
| 64 | Critical | Android UI & ViewModel | [Selected message is stored as an index; prepended history makes actions hit the wrong message](issues/64-selected-message-is-stored-as-an-index-prepended-history-makes-actions-h.md) | `ui C2` |
| 65 | High | Android UI & ViewModel | [Optimistic _state mutations are not written to workspace, so the next event reverts them](issues/65-optimistic-state-mutations-are-not-written-to-workspace-so-the-next-even.md) | `ui H1` |
| 66 | High | Android UI & ViewModel | [Plaintext account password is retained in ViewModel memory between onboarding steps](issues/66-plaintext-account-password-is-retained-in-viewmodel-memory-between-onboa.md) | `ui H2` |
| 67 | High | Android UI & ViewModel | [AppLock leaves the real UI composed and lacks FLAG_SECURE](issues/67-applock-leaves-the-real-ui-composed-and-lacks-flag-secure.md) | `ui H3` |
| 68 | High | Android UI & ViewModel | [Auto-lock is bypassed when signing in after a remote session revocation](issues/68-auto-lock-is-bypassed-when-signing-in-after-a-remote-session-revocation.md) | `ui H4` |
| 69 | High | Android UI & ViewModel | [Older-history pagination can spin in an infinite request loop](issues/69-older-history-pagination-can-spin-in-an-infinite-request-loop.md) | `ui H5` |
| 70 | High | Android UI & ViewModel | [ChatScreen yanks the user to the bottom on every history size change](issues/70-chatscreen-yanks-the-user-to-the-bottom-on-every-history-size-change.md) | `ui H6` |
| 71 | High | Android UI & ViewModel | [ChatScreen local UI state leaks across chats when switching directly](issues/71-chatscreen-local-ui-state-leaks-across-chats-when-switching-directly.md) | `ui H7` |
| 72 | High | Android UI & ViewModel | [Modal bottom sheets have no BackHandler; back navigates the screen behind them](issues/72-modal-bottom-sheets-have-no-backhandler-back-navigates-the-screen-behind.md) | `ui H8` |
| 73 | High | Android UI & ViewModel | [Unbounded in-memory attachment byte retention on failed sends](issues/73-unbounded-in-memory-attachment-byte-retention-on-failed-sends.md) | `ui H9` |
| 74 | High | Android UI & ViewModel | [Editing profile while photo privacy = 'Nobody' permanently clears the server avatar](issues/74-editing-profile-while-photo-privacy-nobody-permanently-clears-the-server.md) | `ui H10` |
| 75 | High | Android UI & ViewModel | [Main-thread SharedPreferences I/O on every state emission](issues/75-main-thread-sharedpreferences-i-o-on-every-state-emission.md) | `ui H11` |
| 76 | High | Android UI & ViewModel | [Cross-thread unsynchronized access to workspace and remoteAttachmentBytes](issues/76-cross-thread-unsynchronized-access-to-workspace-and-remoteattachmentbyte.md) | `ui H12` |
| 77 | Medium | Android UI & ViewModel | [lastSentMessageId is never cleared, replaying entrance animation on every scroll-back](issues/77-lastsentmessageid-is-never-cleared-replaying-entrance-animation-on-every.md) | `ui M1` |
| 78 | Medium | Android UI & ViewModel | [highlightQuery crashes on Unicode case-fold length changes](issues/78-highlightquery-crashes-on-unicode-case-fold-length-changes.md) | `ui M2` |
| 79 | Medium | Android UI & ViewModel | [Search scroll uses unfiltered history.lastIndex](issues/79-search-scroll-uses-unfiltered-history-lastindex.md) | `ui M3` |
| 80 | Medium | Android UI & ViewModel | [Cancellation exceptions swallowed; untracked coroutine survives stopRemoteSync](issues/80-cancellation-exceptions-swallowed-untracked-coroutine-survives-stopremot.md) | `ui M4` |
| 81 | Medium | Android UI & ViewModel | [Success toasts are shown before remote confirmation](issues/81-success-toasts-are-shown-before-remote-confirmation.md) | `ui M5` |
| 82 | Medium | Android UI & ViewModel | [Stale async navigation overwrites the current screen](issues/82-stale-async-navigation-overwrites-the-current-screen.md) | `ui M6` |
| 83 | Medium | Android UI & ViewModel | [Push deep link to a chat is dropped when the app is locked](issues/83-push-deep-link-to-a-chat-is-dropped-when-the-app-is-locked.md) | `ui M7` |
| 84 | Medium | Android UI & ViewModel | [closeProfile() always returns to CHATS from own profile, discarding the active tab](issues/84-closeprofile-always-returns-to-chats-from-own-profile-discarding-the-act.md) | `ui M8` |
| 85 | Medium | Android UI & ViewModel | [isSelectedProvider indirection does not prevent row recomposition](issues/85-isselectedprovider-indirection-does-not-prevent-row-recomposition.md) | `ui M9` |
| 86 | Medium | Android UI & ViewModel | [CircularRevealSnapshotOverlay replays a stale-sized bitmap after rotation](issues/86-circularrevealsnapshotoverlay-replays-a-stale-sized-bitmap-after-rotatio.md) | `ui M10` |
| 87 | Architecture | Android UI & ViewModel | [God ViewModel and single 148-field BunchUiState invalidate every screen on any change](issues/87-god-viewmodel-and-single-148-field-bunchuistate-invalidate-every-screen.md) | `ui A1` |
| 88 | Architecture | Android UI & ViewModel | [Large composables combine navigation, form state, network triggers and layout with recomputed filters](issues/88-large-composables-combine-navigation-form-state-network-triggers-and-lay.md) | `ui A2` |
| 89 | Architecture | Android UI & ViewModel | [AppIcons.sync is never called at startup to self-heal a failed ON_STOP icon switch](issues/89-appicons-sync-is-never-called-at-startup-to-self-heal-a-failed-on-stop-i.md) | `ui A3` |
| 90 | Architecture | Android UI & ViewModel | [Inconsistent phone number validation formats across flows](issues/90-inconsistent-phone-number-validation-formats-across-flows.md) | `ui A4` |
| 91 | High | Build, push, config & tooling | [Supabase auth session tokens are included in Android Auto Backup / device transfer](issues/91-supabase-auth-session-tokens-are-included-in-android-auto-backup-device.md) | `config H1` |
| 92 | High | Build, push, config & tooling | [Lint error: ImageDecoderDecoder.Factory() requires API 28 with minSdk 24](issues/92-lint-error-imagedecoderdecoder-factory-requires-api-28-with-minsdk-24.md) | `config H2a` |
| 93 | High | Build, push, config & tooling | [Lint error: NotificationManagerCompat.notify() MissingPermission](issues/93-lint-error-notificationmanagercompat-notify-missingpermission.md) | `config H2b` |
| 94 | High | Build, push, config & tooling | [Lint error: InvalidFragmentVersionForActivityResult from transitive fragment:1.1.0](issues/94-lint-error-invalidfragmentversionforactivityresult-from-transitive-fragm.md) | `config H2c` |
| 95 | High | Build, push, config & tooling | [FCM notification payload lets Android auto-display pushes without PushPolicy, bypassing client mute/state checks](issues/95-fcm-notification-payload-lets-android-auto-display-pushes-without-pushpo.md) | `config H3` |
| 96 | Medium | Build, push, config & tooling | [Empty ProGuard/R8 rules with isMinifyEnabled = true and no release verification](issues/96-empty-proguard-r8-rules-with-isminifyenabled-true-and-no-release-verific.md) | `config M1` |
| 97 | Medium | Build, push, config & tooling | [Foreground group chat notifications lose the group name](issues/97-foreground-group-chat-notifications-lose-the-group-name.md) | `config M2` |
| 98 | Medium | Build, push, config & tooling | [FCM token is not cleared on sign-out; notifications continue to the signed-out device](issues/98-fcm-token-is-not-cleared-on-sign-out-notifications-continue-to-the-signe.md) | `config M3` |
| 99 | Medium | Build, push, config & tooling | [Token rotation failures silently drop the FCM token](issues/99-token-rotation-failures-silently-drop-the-fcm-token.md) | `config M4` |
| 100 | Medium | Build, push, config & tooling | [Outdated dependencies and resolved coroutines version conflict](issues/100-outdated-dependencies-and-resolved-coroutines-version-conflict.md) | `config M5` |
| 101 | Medium | Build, push, config & tooling | [No CI at all — no build, test, lint or release gate](issues/101-no-ci-at-all-no-build-test-lint-or-release-gate.md) | `config M6` |
| 102 | Medium | Build, push, config & tooling | [Release signing and backend config are not CI/reproducible-ready](issues/102-release-signing-and-backend-config-are-not-ci-reproducible-ready.md) | `config M7` |
| 103 | Medium | Build, push, config & tooling | [pg_net dispatch has no explicit extension creation and fragile Cloud auth](issues/103-pg-net-dispatch-has-no-explicit-extension-creation-and-fragile-cloud-aut.md) | `config M8` |
| 104 | Low | Build, push, config & tooling | [Debug cleartext is global; the intended restricted network security config is dead code](issues/104-debug-cleartext-is-global-the-intended-restricted-network-security-confi.md) | `config L1` |
| 105 | Low | Build, push, config & tooling | [Exported debug receiver with no permission](issues/105-exported-debug-receiver-with-no-permission.md) | `config L2` |
| 106 | Low | Build, push, config & tooling | [Deep-link bunch://chat on exported MainActivity is unauthenticated](issues/106-deep-link-bunch-chat-on-exported-mainactivity-is-unauthenticated.md) | `config L3` |
| 107 | Low | Build, push, config & tooling | [Notification cancel API unused; messageId unused; serviceScope never cancelled](issues/107-notification-cancel-api-unused-messageid-unused-servicescope-never-cance.md) | `config L4` |
| 108 | Low | Build, push, config & tooling | [Docs/code drift across five files](issues/108-docs-code-drift-across-five-files.md) | `config L5` |
| 109 | Low | Build, push, config & tooling | [Hardcoded local Supabase demo anon key in tests](issues/109-hardcoded-local-supabase-demo-anon-key-in-tests.md) | `config L6` |
| 110 | Low | Build, push, config & tooling | [Local Gradle workarounds are committed](issues/110-local-gradle-workarounds-are-committed.md) | `config L7` |

## P0 execution status

| P0 | Issue(s) | Outcome |
| --- | --- | --- |
| P0-1 Phone OTP verification | 01 | `wontfix` — user decided no OTP feature is wanted; original `change_my_phone` restored. |
| P0-2 Auth tokens in Android backups | 91 | Fixed + `BackupRulesTest`. |
| P0-3 AppLock PIN KDF/lockout, composition gating, `FLAG_SECURE` | 63, 67 | Fixed + `BunchViewModelTest`, `AppLockUiBehaviorTest`. |
| P0-4 Selected message index → ID | 64 | Fixed + `BunchViewModelTest`. |
| P0-5 Optimistic `_state` reverted | 65 | Fixed + `BunchViewModelTest`. |
| P0-6 Realtime storm / reconnect replay | 38 | Fixed + `WorkspaceRealtimeRouterTest` + local Supabase integration test. |
| P0-7 Lint errors blocking release | 92, 93, 94 | Fixed — `./gradlew lint` reports 0 errors. |

Verification: `./gradlew lint testDebugUnitTest assembleDebug` BUILD SUCCESSFUL (88 unit/UI tests, 0 lint errors); `BUNCH_INTEGRATION=true` `SupabaseIntegrationTest` and `SupabasePushIntegrationTest` pass against the local Supabase stack.

## What is working well (no action needed)

- ADR-0001's `WorkspaceGateway` seam with two real adapters (`SupabaseWorkspaceAdapter`, `InMemoryWorkspaceAdapter`) and fake-first tests without a DI or mocking framework.
- Authorization helpers in `private` are `SECURITY DEFINER` with `set search_path = ''`, RLS policies use `(select auth.uid())` for initplan caching, and column-level GRANTs are least-privilege in most places (e.g. `update (status)` on `messages`, `private.recovery_codes` with RLS and zero policies).
- Explicit revoke/grant ACL management on public RPCs; `push_recipients_for_message` is `service_role`-only.
- `visible_profiles` (`security_invoker = true`) masks `avatar_url`/`bio` for PostgREST reads (though see `backend H5` / issue 06 for the Realtime bypass).
- Per-recipient-device push outbox with `(message_id, device_key)` uniqueness, mute/hidden/cleared/global filters and `on conflict do nothing` idempotency.
- Session-bound device management with `user_devices.session_id`, revocation in `delete_device`, presence cleanup on `auth.sessions` deletion and deduplicated new-device alerts.
- Per-recipient "delete for me" tombstones, double-tick receipts gated by `user_settings.receipts`, self-chat read ticks and group lifecycle system messages.
- No demo seed data; `seed.sql` is empty by design and demo rows are wiped by migration.
- No secrets in git history; `.env`, `debug.keystore` and `app/google-services.json` are gitignored; release has no cleartext flag; `BunchMessagingService` and `FileProvider` are `android:exported="false"`.
- `@Immutable LagoonColors` with remembered color schemes in `Theme.kt`; sound `AppIcons.kt` alias-switch design.
