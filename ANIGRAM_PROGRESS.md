# Anigram progress

Repository: `inferiority-gad/anigram`
Branch: `feature/anigram-settings-ghostmode`
Last recorded head: `f8402ac048917b89bbd11734f0cf0a3994f082e5`

## Stage 1 — badges and crash diagnostics

Status: **code committed; CI build passed; device verification pending**.

- Commit: `3f873f47cfb2984b493dd44ee5bb66f81b658d63`
- GitHub Actions run #93: `51838886265` — `success`
- Changed `ProfileActivity.java`: badge tap now uses a Drawable-backed Bulletin with badge icon, bold name, explanatory text, and default Bulletin timeout.
- Changed `ApplicationLoader.java`: debug builds save uncaught exception stacktraces to the app-private file `anigram_crash.log`.
- Important: no device crash stacktrace has been collected yet. The exact runtime crash cause is **not confirmed**. Next device check: install the debug APK from run #93, tap each badge, and if it still crashes, export/retrieve `anigram_crash.log` before claiming root cause fixed.

## Stage 2 — Anigram UI and cleanup

Status: **implementation pushed; latest CI pending/running; device verification pending**.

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

- Every completed stage must have a pushed commit and a green GitHub Actions build.
- Report CI success separately from on-device verification.
- Do not mark a feature as working unless its runtime behavior was tested.
- Update this file in each stage commit.
