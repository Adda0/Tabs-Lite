# This fork

This repository is a free software fork of [Tabs Lite](https://github.com/More-Than-Solitaire/Tabs-Lite).
Where this file and upstream's `README.md`, `CLAUDE.md` or `RELEASING.md` disagree, this file wins.

An open-source guitar tablature app for Android with over a million available songs. The free
software edition has no ads, accounts, or subscriptions. Page turner and foot pedal support,
advanced autoscroll, tuner calibration, custom tunings, and chord customization are free. Create,
import, and edit your own tabs, and keep personal notes and ratings on your device.

## What differs from upstream

- Only the `foss` flavor is built, tested and released; `app/build.gradle.kts` disables the `full`
  variants, and `scripts/check-foss-deps.sh` still applies. No Play, Sentry, Firebase or account
  integration is used.
- The app is local-first (`Edition.localFirst`, `ForkEdition.kt`): Pro features are free
  (`AccountRepository.isPlus` is always true), and notes, personal ratings and tabs authored in the
  app stay in Room (`LocalTabsBackend`). Accounts, playlist sync, invites, sharing, Cast and store
  features stay unavailable.
- Local song folders, the `.song` format (`docs/formats/`), per-song data, play history, tags,
  fitting a song to the screen and the extra tab views are fork features.
- Song lists and songs fill the screen by default, as before upstream's adaptive layout; the
  Full-screen layout switch in Advanced settings brings upstream's list-detail panes, navigation
  rail and narrowed lists back. Screens read it through `LocalFullScreenLayout`
  (`ui/common/FullScreenLayout.kt`).
- Keyboards work beyond upstream's tab shortcuts and Ctrl+F (for tablets, and desktops running the
  app in Waydroid): Escape and Alt+← go back, Ctrl+1 to Ctrl+5 open the home pages, Ctrl+, the main
  menu, and Ctrl+/ or ? lists the shortcuts (also in the main menu while a keyboard is connected).
  A ring marks the control that Tab and the arrows select, and Enter presses it; while keys move
  the focus, the home screen composes only the page shown. The shortcuts are in
  `utilities/AppKeyboardShortcuts.kt`, reached from `RootNavHost` and `HomeScreen`.
- The Click sounds switch in Advanced settings silences the system click sound that Compose's
  buttons play (`ui/common/ClickSounds.kt`, around the whole app in `HomeActivity`).

## Keeping rebases cheap

`master` is periodically rebased onto upstream's tip (`upstream` remote; the fork is `origin`).
Upstream's full-flavor, iOS and web sources stay in the tree, unbuilt, so they don't conflict.
Fork code goes into fork-owned files and reaches upstream files through as few lines as possible:

- **Gating:** use upstream's own gates where they already fit (`isPlus`, `proAvailable`); add a
  `localFirst` check only where the fork behaves unlike both upstream editions.
- **Strings:** `res/values/strings_fork.xml` and `plurals_fork.xml`, never `strings.xml`.
- **Settings:** fork preferences, settings and setters live in `data/ForkSettings.kt`
  (`Settings.fork`, `ForkPreference`, `SettingsRepository` extensions).
- **Data:** per-song data in `TabLocalData`, notes and ratings in `LocalTabPersonalData`, authored
  songs in `LocalSong`; DAO methods go into `LocalDataAccess` rather than upstream's `DataAccess`.
- **Tab screen:** fork state is `TabUiState.fork` (`TabForkUiState`) and fork handlers are
  `TabViewModel.fork` (`TabForkController`); `TabScreen` reaches fork UI through `TabForkActions`,
  `TabForkContent.kt` and `TabColumns.kt`.
- **Docs:** fork documentation goes here.

When rebasing, keep the deterministic local song IDs, the file formats under `docs/formats/`, the
chord-sheet display semantics and the preference names earlier versions stored. Run the shared and
app tests, including the migration tests, before landing.

## Database versions

The fork's database version is upstream's version × 100 plus a fork revision (`ForkMigrations.kt`).
`BridgeMigration` turns the old fork's version 29 into upstream's 23 with the fork's tables (2300);
upstream's migration N → N+1 then runs from band N's last fork revision to (N+1) × 100. A fork-only
schema change is one more single-step migration within the current band, added to
`FORK_REVISION_MIGRATIONS`, plus the `@Database` version. Never rewrite a released migration.

## Releasing

Pull requests and pushes to `master` run `.github/workflows/ci.yml` for the foss edition:
`spotlessCheck`, `lintFossDebug`, `testFossDebugUnitTest` (plus `:shared:testAndroidHostTest`), and
`assembleDebug assembleRelease` followed by `scripts/check-foss-deps.sh`.

To release, bump `versionCode` and `versionName` in `app/build.gradle.kts`, add release notes at
`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and push the tag `v<versionName>`.
`.github/workflows/release.yml` then builds and signs the foss APK and creates a **draft** GitHub
Release with the APK and its mapping file; nothing goes to Google Play or Sentry. A `dry_run` run
only uploads a workflow artifact.

The `release` environment's secrets are `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and
`KEY_PASSWORD`. Without the `TABSLITE_*` signing variables the release build is left unsigned, so
F-Droid can sign it; F-Droid reads the store listing from `src/foss/fastlane/metadata`.
