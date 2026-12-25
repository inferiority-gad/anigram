# Anigram progress

Repository: `inferiority-gad/anigram`
Branch: `feature/anigram-settings-ghostmode`
Last implementation commit before this progress update: `992c881a24441dfed027e43e144251259033e942`

## Current task — profile screen (dark and light themes)

Status: **not started; workflow automation committed**.

- Added automatic Android build trigger on every push to `feature/anigram-settings-ghostmode`; retained `workflow_dispatch` for manual builds.
- Workflow commit: `992c881a24441dfed027e43e144251259033e942`.
- The build artifact remains named `anigram-apk`; CI success must be confirmed from the run for the exact pushed SHA before sharing an APK.
- Next implementation scope is only `ProfileActivity`: reproduce the approved profile mockup in dark and light themes; use actual Telegram account data; remove follower/post counters and Premium label; show four bottom tabs including Profile; use sakura as the default background and allow selecting a custom background.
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
- Added the supplied animated `Components.AnigramBadgeDrawable` and routed profile and chat-list badge rendering through it (24dp profile bulletin, 18dp chat-list span).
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
- `ProfileActivity` retains its normal image-updater result callback after the custom-background picker was removed.
- Removed the app-icon picker entry and dialog implementation.
- Removed custom profile-background menu, image view, picker result handler, file loader, and reset action from `ProfileActivity`.
- Removed unverified Ghost Mode switches from the visible UI rather than presenting local preference writes as working privacy controls.
- Tonkeeper now appears in a blue rounded-square tile; the raw wallet address is no longer printed in the support explanation. The existing payment deep link still targets the configured wallet.
- Runtime behavior in light/dark/AMOLED themes and on-device layout are not yet verified.

Audit findings on current branch:
- `AnigramSettingsActivity.java` still has the old icon picker row and `showIconPicker()`; remove both.
- `ProfileActivity.java` still contains the custom profile-background picker, menu items, views, image loading and result handler; remove all related logic and stale saved setting safely.
- `AnigramSettingsActivity.createView()` sets a transparent action bar, matching the black header seen in the supplied light-theme screenshots; use theme-derived action-bar/status-bar colors on all Anigram screens.
- Main settings currently use generic Telegram `TextCell` rows and do not yet have the requested icon tiles, search, grouped rounded cards, or concise section descriptions.
- Ghost settings include several local preference switches whose end-to-end behavior has not yet been verified. Do not present an option as functional until its actual request/storage path is traced and tested; remove unsupported switches from the visible UI.
- `DialogsActivity.java` already sets the main dialogs title to `Anigram` in its normal non-search/non-folder path. Re-check the collapsed-stories transition and fix only the path that actually restores the Telegram title.
- Support screen currently renders Tonkeeper as a plain row; the icon needs a blue rounded tile and the transfer action must keep using the existing wallet destination without displaying the raw address.

Stage 2 acceptance:
- All Anigram settings screens use theme-aware headers and backgrounds in light, dark, and AMOLED themes.
- No custom profile background or app-icon picker remains in UI or runtime logic.
- Consistent Anigram role badge drawable is used in profile and chat list.
- Main settings have a clear Anigram hero/header, search, grouped card rows and colored icon tiles.
- No dead switches or placeholder controls.
- Support Tonkeeper entry has a blue rounded icon tile and opens the existing transfer flow.
- Keep the minimum Android SDK unchanged.

## Stage 3 — plugin engine

Status: **not started**.

Before implementation:
- Compare Anigram's Telegram source revision/version and dependency graph with the public exteraGram plugin engine and plugins-pysdk.
- Confirm compatibility without replacing Anigram's Telegram base.
- Identify all required upstream files, licenses, copyright notices and authors; preserve GPL obligations.
- Implement crash-loop protection only after tracing the plugin lifecycle and persistence model.
- Do not expose install/enable controls until install, load, disable and failure recovery paths are implemented and tested.

## Build and reporting rules

- Every completed stage must have a pushed commit and a green GitHub Actions build. The Android workflow currently uses `workflow_dispatch` only; repository pushes do not start it automatically.
- Report CI success separately from on-device verification.
- Do not mark a feature as working unless its runtime behavior was tested.
- Update this file in each stage commit.
