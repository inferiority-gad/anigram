# Anigram progress

Repository: `inferiority-gad/anigram`
Branch: `feature/anigram-settings-ghostmode`
Latest implementation commit: `cadab33d576d003b59d940b9b40e6f0921ea83dd`

## Current task — profile screen (dark and light themes)

Status: **not started; workflow automation committed**.

- Added automatic Android build trigger on every push to `feature/anigram-settings-ghostmode`; retained `workflow_dispatch` for manual builds.
- Workflow commit: `992c881a24441dfed027e43e144251259033e942`.
- The build artifact remains named `anigram-apk`; CI success must be confirmed from the run for the exact pushed SHA before sharing an APK.
- Next implementation scope is the approved `ProfileActivity` layout in dark and light themes: use actual Telegram account data; remove follower/post counters and Premium label; preserve native media tabs; keep the Sakura background as the fixed default. Custom profile-background selection has been removed after failing on-device testing.
- Do not change chat-list or settings screens in this stage. Device screenshot comparison is still required after installing the APK.

## Stage 1 — badge pipeline

Status: **badge pipeline fixes committed; Supabase Edge Function v17 deployed; Android CI pending manual dispatch; device verification required**.

- Owner Panel checks the server's explicit `ok` response before reporting success.
- Badge assignment clears the cached role for the resolved target ID returned by the server.
- Server-side owner authorization remains mandatory; added the missing `tester` badge code.
- Server audit records the resolved Telegram peer ID, including username targets.
- Removed “Удалить аккаунт” from the Anigram support/settings screen.
- Main dialogs title overlay substitutes “Anigram” when the app title arrives as literal “Telegram”; service-chat titles are not changed.
- AppName in the default, Russian and Ukrainian string resources is already `Anigram`.
- The Components.AnigramBadgeDrawable is the active Anigram badge renderer. Profile bulletin uses a 24dp drawable with 32dp bulletin bounds. Chat-list spans now use matching 18dp drawable bounds (corrected in the 2026-12-26 badge-size commit). The older messenger.AnigramBadgeDrawable source remains present but has no confirmed call site; do not delete until a full reference scan is available.
- Badge lookup now preserves existing cache on HTTP/auth/network failures instead of permanently caching `none`; a successful empty lookup still caches `none`.
- Fixed the Supabase `/badges/lookup` peer-ID filter: the previous double-escaped regex rejected ordinary numeric Telegram IDs, so assigned badges were never returned by lookup.
- Deployed the matching `anigram-api` Edge Function to the Anigram Supabase project as version 17; the live function now contains the corrected numeric-ID regex, `tester` allowlist, resolved target ID response and audit error handling.
- Badge crash root cause remains **unconfirmed** until an actual device stacktrace is collected.

## Stage 2 — Anigram UI and cleanup

Status: **implementation pushed in earlier commits; device verification pending**.

- Main Anigram settings action bar now uses the active theme instead of transparent black.
- Main category rows now use colored rounded icon tiles, rounded theme-aware card surfaces, margins, and title/subtitle layout.
- Added search to the main Anigram settings screen and explanatory text rows beneath existing settings toggles.
- Collapsed stories title overlay now substitutes `Anigram` for the app-name resource on the main dialogs screen.
- `ProfileActivity` retains its normal image-updater result callback.
- Removed the app-icon picker entry and dialog implementation.
- Custom profile-background selection was removed from `ProfileActivity`; the theme-appropriate Sakura asset is applied directly.
- Removed unverified Ghost Mode switches from the visible UI rather than presenting local preference writes as working privacy controls.
- Tonkeeper now appears in a blue rounded-square tile; the raw wallet address is no longer printed in the support explanation. The existing payment deep link still targets the configured wallet.
- Runtime behavior in light/dark/AMOLED themes and on-device layout are not yet verified.

Audit findings on current branch:
- `AnigramSettingsActivity.java` still has the old icon picker row and `showIconPicker()`; remove both.
- `ProfileActivity.java` custom profile-background picker and result handling have been removed in commit `cadab33d576d003b59d940b9b40e6f0921ea83dd`.
- `AnigramSettingsActivity.createView()` sets a transparent action bar, matching the black header seen in the supplied light-theme screenshots; use theme-derived action-bar/status-bar colors on all Anigram screens.
- Main settings currently use generic Telegram `TextCell` rows and do not yet have the requested icon tiles, search, grouped rounded cards, or concise section descriptions.
- Ghost settings include several local preference switches whose end-to-end behavior has not yet been verified. Do not present an option as functional until its actual request/storage path is traced and tested; remove unsupported switches from the visible UI.
- `DialogsActivity.java` already sets the main dialogs title to `Anigram` in its normal non-search/non-folder path. Re-check the collapsed-stories transition and fix only the path that actually restores the Telegram title.
- Support screen currently renders Tonkeeper as a plain row; the icon needs a blue rounded tile and the transfer action must keep using the existing wallet destination without displaying the raw address.

Stage 2 acceptance:
- All Anigram settings screens use theme-aware headers and backgrounds in light, dark, and AMOLED themes.
- No custom profile background or app-icon picker remains in UI or runtime logic; Sakura remains the fixed profile background.
- Consistent Anigram role badge drawable is used in profile and chat list.
- Main settings have a clear Anigram hero/header, search, grouped card rows and colored icon tiles.
- No dead switches or placeholder controls.
- Support Tonkeeper entry has a blue rounded icon tile and opens the existing transfer flow.
- Keep the minimum Android SDK unchanged.

## Ghost Mode — verified code paths

- Exposed two real controls backed by existing request guards in MessagesController: suppress outgoing typing/uploading status requests and suppress read-history requests.
- Online-status hiding and story-view stealth are not implemented and remain unavailable; no fake switches are shown.
- Runtime/device verification is still required, including ensuring unread-state behavior is acceptable.

- Ghost Mode now exposes three existing request guards: suppress online-presence updates, typing/uploading status, and read acknowledgements. The app cannot guarantee a server-side hidden-online state independently of Telegram privacy settings; story-view stealth is not implemented.
- Spy Mode UI now exposes only deleted-message and edit-history capture, exceptions, export, and the local history viewer. Unsupported attachment/read-time/last-online toggles were removed.

## Stage 3 — plugin engine

Status: **not started**.

Before implementation:
- Compare Anigram's Telegram source revision/version and dependency graph with the public exteraGram plugin engine and plugins-pysdk.
- Confirm compatibility without replacing Anigram's Telegram base.
- Identify all required upstream files, licenses, copyright notices and authors; preserve GPL obligations.
- Implement crash-loop protection only after tracing the plugin lifecycle and persistence model.
- Do not expose install/enable controls until install, load, disable and failure recovery paths are implemented and tested.

## Build and reporting rules

- Workflow hardening commit: set job timeout to 120 minutes and `cancel-in-progress: false`; the previous run #8 was canceled during WebRTC native compilation, not by a Gradle compiler error. A later push had canceled the in-flight run due to the previous concurrency setting.

- Every completed stage must have a pushed commit and a green GitHub Actions build. .github/workflows/android.yml is configured for pushes to this branch and manual workflow_dispatch. Confirm the run for the exact stage SHA before calling it green.
- Report CI success separately from on-device verification.
- Do not mark a feature as working unless its runtime behavior was tested.
- Update this file in each stage commit.


## Follow-up fixes — 2026-12-26

- Removed a duplicate `Открыть историю` navigation row from the Spy Mode settings list. The history viewer is now listed once.
- This is a small UI correction only; it does not complete the profile redesign, fixed Sakura background, remaining chat/settings polish, or on-device verification.
- Current next priority remains the approved profile screen while preserving Telegram's native media tabs and account data.

## Profile work started — 2026-12-26

- Added a purple Anigram accent ring over the owner's own profile avatar, without replacing Telegram's native avatar view, click handling, account data, or media tabs.
- This is the first small visual element from the approved profile direction, not a completed profile redesign. fixed Sakura background, profile cards/actions, layout comparison, and device testing remain outstanding.

## Final task audit — 2026-12-26

Requested stages and verified state at audit:
- Badge drawable: org.telegram.ui.Components.AnigramBadgeDrawable already exists and is referenced by the profile bulletin and badge controller. The controller previously created an 18dp drawable but constrained its chat-list ImageSpan to 16dp; this stage changes the span bounds to 18dp and invalidates after alpha changes. Profile bulletin uses 24dp intrinsic size and 32dp display bounds. Owner Panel/server issuance code exists; crash-free tap and issuance still require device/server verification.
- Main dialogs title: DialogsActivity explicitly sets Anigram for the primary dialogs page and title overlay. Other selector/search/folder screens intentionally retain contextual titles; verify only the main chats header on device.
- Ghost Mode: current settings source explicitly says its switches are hidden because server/network handlers are not confirmed. Do not re-enable local-only switches as working privacy controls. Read, typing, online, and story stealth remain unverified/not exposed.
- Spy Mode: current UI exposes local deleted/edit history preferences, but the full message lifecycle interception, retention, and in-chat history viewer have not been verified. Treat as unverified until traced and tested.
- UI: settings/support screens have partial Anigram styling; profile redesign and matching chat-list/theme work are incomplete. Native profile media tabs must remain intact. Sakura background is present in code; visual appearance still requires device verification.
- TON: support screen contains a payment deep link and Owner Panel contains a TON transaction review flow. No independent server-side chain confirmation or automatic supporter grant has been verified from this source audit. Do not label payment verification complete.
- exteraGram plugins: engine is not implemented. Stage 3 remains not started; no plugin install/execute controls should be exposed. Preserve source licenses and isolate third-party code before any future enablement.
- Mockup: visual reference is available in the conversation, but design/mockup.png has not yet been committed.
- Build: run 51854091083 is still the previous workflow run for SHA bebbd204aa282c8eee2e103442d3e4c6bbf5f4f5; its Gradle Build step was observed in progress. No green build or APK is verified at this audit.

## Profile implementation — 2026-12-26

- The approved screenshot is now available in the conversation: center column is the profile reference; left is chats; right is settings.
- Preserved Telegram's existing profile/avatar/media components and native media tabs; no replacement bottom navigation is being added inside ProfileActivity.
- Added a scalable purple sakura vector backdrop resource for the self-profile hero container as the first implementation step.
- This does **not** complete the profile: custom image selection, full hero/card/action layout, removal of unwanted counters/Premium presentation, light-theme adaptation, and visual/device verification remain outstanding. Do not call the profile finished until those are implemented and tested.

## Profile implementation — stage 1: rounded cards

- Run #120 completed successfully for SHA `96450ef09f8f30cb995f9ce1a74064068b1825a4`; artifact `Anigram-arm64-debug-apk` was uploaded.
- Added the first profile-card styling pass for the signed-in user's profile: rounded 14dp theme-aware surfaces on profile information/action rows, with 12dp horizontal margins and 3dp vertical spacing.
- Card styling is limited to the owner's profile and relevant text/detail/about row types; other users' profiles and native shared-media tabs are not intentionally changed.
- This is stage 1 only. Buttons and custom background selection remain outstanding. Runtime appearance and interactions still require device verification.


## Profile implementation — stage 2: action buttons

- Styled the signed-in user's native profile action buttons with a softer 20dp corner radius.
- Other users' profiles retain Telegram's original 16dp radius.
- Kept the existing native action definitions, touch handling, accessibility provider, and click callbacks unchanged.
- This is a visual styling pass only; button behavior still requires on-device verification.
- Stage 3 (custom profile background selection) remains outstanding.


## Profile implementation — stage 3: custom background picker

- Added a profile customization entry to choose an image using Android's document picker and persist read access to the selected URI.
- The signed-in user's profile hero loads the saved image with downsampling; if no image is selected or it becomes unavailable, the theme-appropriate Sakura background is restored.
- Added a reset action to return to Sakura. Settings are stored locally and do not affect other profiles or Telegram media tabs.
- CI and runtime verification are pending; do not mark the picker as device-tested until it is exercised on Android.


## Profile implementation — stage 4: Anigram card accent

- Added a subtle 1dp violet outline to the existing rounded information cards on the signed-in user's profile.
- The outline uses a fixed low-alpha Anigram accent and leaves Telegram theme-derived card fills, row layout, click behavior, other users' profiles, and native media tabs unchanged.
- This is a visual-only refinement; contrast and appearance in light/dark/AMOLED themes require on-device review.
- CI verification is pending for this commit.


## Profile implementation — stage 5: custom background picker

- Added owner-only actions to the profile's existing overflow menu to choose a custom image or restore the default Sakura background.
- The picker uses Android's document provider, requests persistent read permission, and stores only the selected content URI locally.
- The existing background loader applies the selected image; unavailable images fall back to the theme-appropriate Sakura asset.
- CI compilation and device-level picker/permission verification are pending.


## Profile implementation — stage 6: card depth

- Added a restrained 1dp elevation to the existing rounded, violet-outlined owner profile information cards.
- Kept card fills theme-derived and preserved existing row types, dimensions, click handling, other-user profiles, and native media tabs.
- This is a small visual refinement, not completion of the full mockup. Light/dark/AMOLED appearance and scroll behavior still require on-device review.
- CI must pass for this commit before proceeding.


## Profile implementation — stage 7: background image memory safety

- Reduced the maximum decoded profile-background dimension from 2048px to 1600px.
- Decode custom profile backgrounds using RGB_565 with dithering to reduce bitmap memory use.
- Reject invalid image dimensions and handle a null content stream explicitly; existing fallback-to-Sakura behavior remains in place.
- This protects the custom background feature from unnecessarily large bitmap allocations. CI and real-device gallery/rotation checks remain required.

## Profile background callback routing fix — 2026-12-26

- Updated the custom-background document picker to call `BaseFragment.startActivityForResult(...)` so Telegram's navigation layout can route the result back to `onActivityResultFragment`.
- The previous direct `getParentActivity().startActivityForResult(...)` call could bypass that fragment-result path.
- This is a code-path correction only. Gallery selection, image persistence, reset behavior, and visual appearance still require Android device verification.
- Fix commit: `6d6f769b86ac95db469494dae3a99e67222eec79`.


## Profile background rollback — 2026-12-26

- Removed the non-working custom profile-background picker, overflow-menu entries, save/reset methods, and result-handler branch from `ProfileActivity.java`.
- The profile now applies the built-in Sakura asset directly, selecting the dark/light variant from the active theme.
- Preserved Telegram's normal profile image-updater callback and native media tabs.
- Commit: `cadab33d576d003b59d940b9b40e6f0921ea83dd`.
- Next: confirm the Android build for this exact commit, then continue profile layout/settings cleanup. Device verification remains separate from CI.


## 2026-12-26 — remove stale profile-background controls

- Removed the broken custom-background picker and reset entries from the Anigram customization screen; the profile now has one fixed Sakura background and no misleading controls that claim to save an image.
- The profile still uses Telegram's native account fields: name, username, and bio. The native bio row is populated from `userInfo.about`; when no bio is set, Telegram's normal empty-bio prompt is shown. The bio row opens Telegram's native profile editor.
- This is a source-level verification only. A successful CI build and on-device check are still required; no claim is made that the full profile redesign is finished.


## 2026-12-26 — Ghost Mode and customization audit

- Fixed Ghost Mode typing suppression so it is checked before both regular-chat and secret-chat typing requests. The cancel-typing action is deliberately allowed through so an already active typing state can be cleared.
- Clarified that Ghost Mode read-receipt suppression applies to ordinary chats; secret-chat read confirmations are not blocked because they are tied to secret-chat timer behavior.
- Removed the nonfunctional Ghost Mode chat-list icon toggle from Customization. The deleted-message marker and translucency controls are now explicitly labeled as preview-only; profile ID/DC remains a real profile display setting.
- Confirmed Spy Mode history capture is connected to message update/deletion processing and is stored locally. Coverage remains limited to events the client receives and text content; it is not a server-side archive.
- CI has been triggered by the code commits. Each newer push may cancel an older queued build; only the latest run for the current branch head should be treated as authoritative.


## 2026-12-26 — settings honesty and Spy history usability

- Removed the inactive Local Premium and ad-blocking switches from General settings. They had no verified runtime implementation and were misleading as working controls.
- Updated Ghost Mode descriptions to match the inspected code: typing suppression is checked in the shared sendTyping path, including secret chats; read-receipt suppression blocks the main client read paths but does not promise universal invisibility and still needs device testing.
- Wrapped Spy Mode history in a scroll container so users can reach older entries instead of only seeing the first screenful.
- Source changes committed; verify with CI and on-device testing before marking these flows complete.

- Spy Mode history entries now support text selection and one-tap copying; the history screen remains scrollable.


## 2026-12-26 — remove inactive chat appearance controls

- Removed the deleted-message marker, deleted-message translucency, and chat-list Ghost indicator switches from the customization screen because they are not integrated into real chat rendering.
- Kept the visual sample but explicitly labelled it as a preview, not a live feature.
- Kept the profile ID/DC display option, which is wired into ProfileActivity.
- Spy history audit: the viewer reads the combined local deleted-message and previous-edit tables, newest first, capped at 200 entries. Deleted-message capture runs before local deletion processing; only incoming messages present in the local database can be retained. This remains best-effort local capture, not a server archive.


## 2026-12-26 — Spy Mode edit-history dialog guard

- Tightened edit-history capture: an in-memory message is now used as the previous version only when its dialog ID matches the edited message's dialog ID.
- If the in-memory ID lookup returns a message from a different dialog (message IDs can repeat across chats), capture falls back to the edited message's own dialog database row.
- This prevents a same-ID message from another chat being saved as the previous version. Runtime behavior still requires APK/device testing.


## 2026-12-26 — Spy Mode deletion safety

- Hardened the database deletion path: Spy Mode now records only successfully deserialized incoming messages in this path, and skips outgoing messages. This aligns it with the main deletion-capture path and avoids retaining the user's own sent messages as intercepted deletions.
- Added a null guard around message deserialization before reading message fields.
- Runtime verification remains pending on a built APK.


## 2026-12-26 — customization wording correction

- Replaced the inaccurate “preview” wording on the customization screen: no live message-style preview is currently rendered there.
- The screen now states that deleted-message styling and the Ghost indicator are not yet connected to chat rendering and will appear after implementation and testing.


## 2026-12-26 — Ghost Mode read-receipt coverage

- Added the Ghost Mode read-receipt guard to the separate media-content read path and both mention-read entry points in MessagesController.
- This closes client-side paths that could otherwise send content-read or mention-read requests while `ghost_no_read` is enabled. Runtime behavior still requires device testing; this is not a guarantee of universal invisibility.


## 2026-12-26 — Profile technical label accuracy

- Clarified the Anigram profile technical row label: its DC value comes from the profile photo's `dc_id`, not a verified account/server location. The UI now labels it as the photo data center to avoid implying it identifies the user's current location.
- Native Telegram Bio and username rows remain in place; the Bio editor opens Telegram's existing UserInfoActivity. No fake profile fields were added.

## Spy Mode source audit — 2026-12-26

- Rechecked the current message-edit interception in `MessagesController`: previous text is captured from the in-memory message only when its dialog ID matches; otherwise the storage fallback reads the matching `messages_v2` row for that dialog and message ID.
- Rechecked deletion capture in `MessagesStorage`: records only successfully deserialized incoming messages, skips configured excluded dialogs, and keeps a local deleted-message record. This remains best-effort and depends on the client receiving the deletion update while the original message row is still available.
- The history viewer queries both local tables, sorts by event date descending, and displays at most 200 combined entries. This is a display limit, not a retention/cleanup policy; older records can remain in the local database.
- The viewer supports text selection and tap-to-copy. It does not yet navigate back to the original chat/message or provide per-entry deletion controls.
- These findings are source-level only. Actual capture, persistence after restart, export, and UI behavior still require installation and device testing. Spy Mode is not a server-side archive and cannot recover events the client never received.

## Spy history copy UX — 2026-12-26

- Replaced the whole-card tap-to-copy gesture with a visible, dedicated “Копировать текст” action on each history card.
- Kept message text selectable, so users can select only part of a saved message without triggering a copy of the entire entry.
- Device verification is still required for touch behavior and clipboard access.

## Spy Mode export audit — 2026-12-26

- Rechecked the database export implementation: it creates dedicated `anigram_deleted_messages` and `anigram_message_edits` tables in the exported database and copies all rows from both local tables. Edit history is not omitted from this export path.
- The per-message edit query returns prior text versions ordered oldest to newest. The main Spy history screen instead combines deleted and edited records and shows the newest 200 events across both types.
- History and export are local database features. Export copies the stored text records; it does not include the original media payloads or reconstruct events missed while the client was offline.
- Persistence across an app restart follows from storage in the local SQLite database, but successful export/open/restore and restart behavior still need device testing.

## Settings wiring audit — 2026-12-26

- Confirmed the Ghost Mode and Spy Mode switches read and write the same `anigram_config` SharedPreferences namespace used by the feature code, with `apply()` persistence.
- Removed an obsolete click-handler branch for a `ghost_mode_enabled` key that no longer exists in the visible settings rows. Current individual privacy switches now simply persist their own value and refresh their row.
- This is a source-level wiring check only; settings surviving process death/relaunch and each feature's runtime behavior still need device verification.

## Own profile details — 2026-12-26

- Added the Anigram ID / profile-photo data-center row to the account owner's own profile screen, controlled by the existing `custom_profile_id_dc` preference.
- The row reuses the existing profile-cell binder and copy-ID action; it does not create or fabricate profile data. Native Telegram username and bio rows remain unchanged.
- Needs APK/device verification to confirm placement and rendering in the account owner's profile view.

## Ghost Mode online-status audit — 2026-12-26

- Traced the online-status update branch in `MessagesController`: when `ghost_no_online` is enabled, periodic online refresh requests are skipped; when the client enters the paused/offline branch, it can send the normal offline status update.
- Clarified the settings description: this is not a guarantee of instant disappearance of an already-active status. Timing, connectivity, and Telegram privacy settings still matter.
- Typing suppression covers the shared outgoing typing/uploading action path. Read-confirmation guards cover the main content-read, mention-read, queued-read, and dialog-read paths. Secret-chat behavior remains subject to separate testing and is not promised as universally hidden.

## Spy Mode storage-path audit — 2026-12-26

- Traced the delete-update handler: it calls `markAnigramMessagesAsDeleted` on the storage queue before the normal local deletion handling, and the capture routine resolves the dialog ID from the stored row. Normal non-channel IDs and channel-scoped IDs use separate queries.
- Incoming text is saved locally; outgoing messages and chats in the Spy Mode exception list are skipped. The history screen combines deleted-message records and previous edit versions, newest first, with a 200-row display cap.
- Export copies both history tables. This remains best-effort client-side text history: it cannot recover events the client never received and does not archive media payloads.
- No additional source change was justified by this pass; runtime behavior, deletion races, and persistence still require APK/device testing.

## Profile row interaction fix — 2026-12-26

- Found that the owner's profile uses a restrictive `isEnabled` allowlist. The newly added Anigram ID/DC row was rendered but omitted from that allowlist, so its row tap/copy action could be disabled on the owner's own profile.
- Added `anigramIdDcRow` to the enabled-row condition. The existing row renderer and copy action are unchanged. APK/device verification is still required.

## Spy Mode storage and history audit — 2026-12-26

- Confirmed the deleted-message path is connected to incoming delete updates: with Spy Mode enabled, the client captures stored message text before the normal deletion path and keeps the local message row available for deleted-state UI handling.
- Capture queries the local message database, filters outgoing messages and configured exclusions, and stores text plus dialog/message IDs and deletion time. Messages unavailable in the local database, media payloads, and missed events cannot be reconstructed.
- Edit-history capture stores previous text versions in local SQLite, with a same-dialog check for the in-memory message and a database fallback when needed.
- The history screen combines deleted-message and edit rows, orders them newest first, and limits visible results to 200. Export copies both tables and all stored rows, not just the visible 200.
- This is a source-level audit only. Runtime ordering, persistence after restart, channel/secret-chat coverage, and export opening still require APK/device tests.

### Ghost Mode — topic read-all guard
- `MessagesController.markAllTopicsAsRead` now exits immediately while `ghost_no_read` is enabled. This prevents the bulk topic action from resetting local unread counters after the normal read path has been blocked.
- This is a source-level consistency fix; runtime behavior still requires APK/device testing.

### Spy Mode — deleted-message capture connection
- Connected `MessagesStorage.markAnigramMessagesAsDeleted` to the normal message-delete flow in `MessagesController` before the regular storage deletion is queued. Both operations use the same storage queue, preserving capture-before-delete ordering.
- This fixes a missing call site found during source audit. It covers the ordinary delete path; scheduled, quick-reply, welcome/ephemeral, and other special message modes are not claimed as covered.
- Runtime capture and persistence still require APK/device testing.

### Spy Mode — scope wording audit
- Settings now describe deleted-message and edit-history capture as local text capture for ordinary messages already available to the client.
- The UI explicitly says coverage of secret chats, scheduled messages, and special message modes is not confirmed; attachments, read history, and online history are not supported.

### Spy Mode — export integrity checks
- Export now runs SQLite `PRAGMA integrity_check` against the generated database and aborts if the result is not `ok`.
- On Android 10+, publishing the completed file in Downloads now checks the MediaStore update result; a failed publish is reported as an error and the pending item is cleaned up.
- These are source-level safeguards. Opening the exported database in a separate SQLite viewer and confirming its contents still requires device testing.

### Spy Mode — failed export cleanup
- If export creation or SQLite integrity validation fails, the temporary database is closed and the incomplete cache file is deleted before the error callback is delivered.
- This prevents a partial export from being mistaken for a completed backup or accumulating in the app cache. Device-level failure-path testing remains outstanding.

### Spy Mode — exception storage error reporting
- Loading the exclusion list now returns an explicit error instead of presenting a database read failure as an empty list.
- Adding/removing an exclusion now reports success or failure to the settings UI; the success toast and list refresh happen only after the database operation succeeds.
- This closes a misleading-UI path. Runtime persistence across process restart still requires device testing.

### Spy Mode — history read error handling
- History loading now returns database read errors separately from a genuinely empty history.
- The history screen displays an explicit load-error message instead of telling the user there are no records when SQLite failed.
- Ordering remains newest-first with the existing 200-entry screen limit; device-level date/time and persistence checks remain outstanding.

### Spy Mode — history presentation polish
- Empty-text history entries retain their explicit “без текста” label but no longer show a copy action that would copy an empty string.
- History ordering now has deterministic tie-breakers for records with the same timestamp, while keeping newest entries first and the 200-entry limit.


### Spy Mode — missing timestamp display
- History entries with a non-positive timestamp now display “дата неизвестна” instead of a misleading January 1970 date. Valid Unix-second timestamps continue to use the device's localized date/time format.
- This is a display fallback only; it does not change stored timestamps or infer missing dates.


### Spy Mode — stable ordering for same-timestamp edits
- Extended the history query's tie-break sequence with each source table's SQLite `rowid`. Multiple edit versions for the same dialog/message and identical edit timestamp now have a stable insertion-order tie-break, rather than relying on SQLite's unspecified row order.
- Newest-first timestamp ordering, event-type/dialog/message tie-breaks, and the 200-row display cap are unchanged.

### Spy Mode — export row-count verification
- Export now counts each successfully copied deleted-message and edit-history row, then checks both counts against the completed SQLite export before running the integrity check.
- A mismatch aborts the export and uses the existing incomplete-file cleanup path, so a structurally valid but incomplete backup is not reported as successful.
- This adds a source-level completeness check; opening and comparing a real exported file still requires device testing.


### Spy Mode edit-history empty previous text consistency
- Aligned the in-memory edit-capture path with the database fallback: a non-null previous message text is now retained even when it is empty, so edits from an empty-text state are not silently omitted by one capture path.
- This records text state only; it does not preserve media payloads or prove that every Telegram edit event reaches the client.


### Spy Mode — exclusion lookup fail-closed behavior
- If the local exclusion table cannot be queried, Spy capture now skips the event instead of treating the chat as not excluded. This prioritizes honoring a user's exclusion choice over retaining additional history during a database error.
- The settings screen continues to report exclusion-list read failures separately; persistence and database-error behavior still need device-level verification.


### Spy Mode — outgoing edit-history exclusion
- Both the in-memory edit capture path and the database fallback now skip outgoing messages. This keeps the edit-history feature limited to incoming message text, matching the deleted-message capture policy.
- This is a source-level guard; incoming/outgoing edit behavior still needs device verification.


### Spy Mode — storage-queue ordering audit
- Verified the update-processing order for edit-history fallback: the previous message is read from `messages_v2` and the capture task is posted to the storage queue while updates are being processed; the updated message batch is queued for `putMessages` later in the same processing flow. The FIFO storage queue therefore reads the prior row before it is replaced in this path.
- Verified ordinary message deletion queues `markAnigramMessagesAsDeleted` immediately before the regular `markMessagesAsDeleted` operation, preserving capture-before-delete ordering on the same storage queue.
- These are source-order checks; device-level tests with real incoming edits/deletions are still required.


## Build pipeline and dialogs Ghost toggle — 2026-12-26

- Added Gradle dependency/build caching to the Anigram APK workflow and a persistent ccache for Android NDK/CMake compiler outputs. CMake routes C/C++ compilation through ccache so unchanged native translation units can be reused on later builds.
- The target branch uses the APK workflow as its single build gate; the duplicate generic CI workflow no longer launches a second full Android build for this branch.
- Removed the empty “Основные настройки мода” entry from the main Anigram settings list.
- Rewired the dialogs-header Ghost icon to toggle the three implemented Ghost controls (online, typing, and ordinary-chat read receipts) together instead of changing the unused `ghost_mode_enabled` preference.
- Story-view stealth remains unimplemented. The Ghost network controls require device testing.
- Profile source retains Telegram's phone, username, About and native media tabs, plus the optional Anigram ID/photo-DC row. Sakura is attached to the self-profile header container. A custom background picker and reset-to-Sakura actions have been restored using the BaseFragment result bridge; build and device verification remain pending.
- The payment submission endpoint currently records TON transaction hashes as pending and does not independently query the TON blockchain. Admin authorization is checked server-side, but automatic on-chain payment verification is not complete.
- Spy Mode stores local deleted/edit text history and exposes a history viewer/export. `ChatMessageCell` contains the deleted-label, color and translucency rendering hooks; the in-memory message deletion path retains incoming deleted objects for that marker. The persistent capture call was missing and has now been connected before database-row deletion. End-to-end capture and display still need device validation.
- This commit is a build-pipeline and correctness pass, not completion of every requested visual/runtime feature. Do not label the baseline finished until the remaining items are implemented and verified.


## Correction — Ghost and customization controls audit — 2026-12-26

- Removed the unsupported story-view stealth switch. No request-level story-view suppression was verified, so it must not be presented as a working feature.
- Restored the dialogs-header Ghost master toggle to the three existing controls only: online refresh suppression, typing/uploading suppression, and ordinary-chat read acknowledgements. The master toggle no longer writes an unused `ghost_no_stories` preference.
- Removed the deleted-message visibility and translucency switches from Customization because they are not connected to real chat-cell rendering. The color picker is explicitly a preview-only control; its description no longer claims to style real deleted messages.
- Kept the profile ID/photo-DC switch, which is wired to the owner's profile technical row.
- This correction supersedes the immediately preceding commit's unsupported story-toggle and chat-style claims. CI and Android runtime verification remain pending.


## Theme consistency — Anigram sub-screens — 2026-12-26

- Applied the active Telegram theme's action-bar background to Customization, Owner Panel, Support, and the Anigram connection screen. Main Anigram Settings and Spy history already used the theme-derived action-bar color.
- This prevents these screens from retaining a transparent or default-black header when the user switches between light and dark themes. Device contrast and status-bar appearance still require runtime verification.


## Correction — live deleted-message styling and profile background — 2026-12-26

- Rechecked `ChatMessageCell`: `custom_deleted_marker` controls the deleted label, `custom_deleted_translucent` controls message alpha, and `custom_deleted_label_color` controls the label color in actual chat cells. The previous note claiming these controls were preview-only was incorrect.
- Restored both live switches in Customization and made the preview reflect their state. The explanatory text now states the actual limitation: Spy can only preserve messages already present in the local database when Telegram delivers the deletion event.
- Restored the self-profile background picker and reset-to-Sakura actions. The image is copied into app-private storage (20 MB limit) so access does not depend on a persistent gallery URI; the previous picker-routing issue was addressed by using BaseFragment's `startActivityForResult` bridge.
- These source changes still require a successful Actions build and on-device verification.


## Spy capture integration correction — 2026-12-26

- The active implementation now calls the internal Spy capture routine synchronously from the normal-message deletion storage path. It is gated to `ChatActivity.MODE_DEFAULT`, skips outgoing messages and excluded dialogs, and executes before the corresponding `messages_v2` rows are deleted.
- The old public helper remains as a queue-safe entry point, but the normal deletion flow no longer posts a second task that could run after deletion.
- This is source-level integration only. Verify with a real incoming message deleted by another account, then confirm the history entry and in-chat deleted label.
