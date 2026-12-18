# CI and releases

Pull requests are checked by [`.github/workflows/ci.yml`](.github/workflows/ci.yml), and releases are built, signed and published by [`.github/workflows/release.yml`](.github/workflows/release.yml). Nothing needs to be built on a personal machine.

This fork builds only the **foss** edition (F-Droid and GitHub Releases), which reads public data through `https://tabslite.com/api/v1` and ultimate-guitar.com and keeps personal data on the device. Upstream's full-flavor, iOS and web sources remain in the tree for future merges, but their build variants are disabled and they are not part of this fork's releases.

## Pull request checks

Every PR to `master` (and every push to `master`) runs four jobs in parallel, for the foss edition. All four are required to merge.

| Check    | Gradle tasks                                                       |
|----------|--------------------------------------------------------------------|
| `format` | `spotlessCheck`                                                    |
| `lint`   | `lintFossDebug`                                      |
| `test`   | `testFossDebugUnitTest`                      |
| `build`  | `assembleDebug assembleRelease`, then `scripts/check-foss-deps.sh` |

`assembleRelease` runs R8, so minification problems show up on the PR (debug-signed, no Sentry upload). `scripts/check-foss-deps.sh` fails if the foss build depends on Firebase, Google Play services, Play Billing or Sentry. It runs the same kind of check as F-Droid's scanner, so a PR that would break the F-Droid build fails CI first.

Run the same checks locally with:

```
./gradlew spotlessCheck lintFossDebug testFossDebugUnitTest assembleDebug assembleRelease
scripts/check-foss-deps.sh
```

## Cutting a release

1. In a PR, bump `versionCode` and `versionName` in `app/build.gradle.kts` (`versionCode` is the version with the dots removed and a trailing zero: 5.0.0 is 5000). Add release notes at `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, used for the GitHub Release body. Merge the PR.
2. Tag the merge commit and push the tag. The tag must equal `v` + `versionName`, or the workflow fails.
   ```
   git checkout master && git pull
   git tag v5.0.0
   git push origin v5.0.0
   ```
3. The Release workflow starts by itself. It builds and signs the foss APK, creates a **draft** GitHub Release with the APK and its mapping file, and uploads nothing to Google Play or Sentry.
4. Publish the draft GitHub Release.
5. F-Droid picks up the new tag by itself (see [F-Droid](#f-droid)) and builds the foss flavor within a few days.

**Dry run:** Actions → Release → *Run workflow* with `dry_run` checked builds and signs the app and uploads the files as a workflow artifact only: no GitHub Release and no uploads.

**Local signed builds (optional):** the `release` signing config reads `TABSLITE_KEYSTORE_FILE`, `TABSLITE_KEYSTORE_PASSWORD`, `TABSLITE_KEY_ALIAS` and `TABSLITE_KEY_PASSWORD`, and leaves the build unsigned when they're unset, so F-Droid can sign it.

## Android TV and Google Cast

The same AAB runs on Android TV, so a release to Google Play reaches TVs once the TV form factor is turned on. Once, before the first release with TV support:

1. **Try it on a TV**, with an Android TV that has Google Cast built in and a phone on the same Wi-Fi, using release builds, since R8 only runs there. Already checked on a real TV with debug and release builds: discovery, launching from the screensaver, opening and switching tabs, every control both ways, stopping from either end, the phone's Wi-Fi going off, and the phone app being killed. Still to check:
   - casting to a TV without the app, once `cast.html` is deployed (it should offer to install it)
   - waking a TV that's off
   - moving to the playlist's next song from the phone
   - a private tab sent to a TV that isn't signed in
   - a physical remote: the D-pad through every screen, typing a search, scrolling and autoscroll
   - an Android 17 phone, and an iPhone as the remote
2. **Publish the Cast application** in the [Google Cast console](https://cast.google.com/publish): `57B97574`. A TV with the app runs it under another ID (`624D42D1`), which the Cast backend makes from the Android TV settings of `57B97574`; it may show up in the console as a second application, which can be deleted (checked on 2026-12-17: casting still worked after deleting it and restarting the TV). Until then only TVs registered there as test devices can be cast to, and everyone else's Cast button finds nothing.
3. **Turn on Android TV in the Play Console** (Test and release → Advanced settings → Form factors), and add the TV banner (`fastlane/metadata/android/en-US/images/tvBanner.png`, 1280 × 720) and the screenshots in `fastlane/metadata/android/en-US/images/tvScreenshots` to the store listing. Google reviews the app against its TV quality guidelines.
4. **Delete expired TV sign-in codes** automatically, as the privacy policy says happens, with a TTL policy on `tvSignIns` (the command is in the backend repository's README).

F-Droid builds the foss edition, which runs on Android TV but has no Google Cast.

## Release secrets

The Release workflow runs in the `release` environment (Settings → Environments), which only deploys `master` and `v*` tags. Its secrets are `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` (the release signing key). Replace one by editing it there.

## F-Droid

F-Droid builds the `foss` flavor from source and signs it with its own key, so its APK can't update the Play or GitHub Releases installs (or the other way round) even though they share the application ID `com.gbros.tabslite`.

**Signing.** F-Droid builds without the `TABSLITE_*` variables, so the foss release build is left unsigned (`app-foss-release-unsigned.apk`) for F-Droid to sign, rather than using the debug key. The release workflow sets the variables, so `tabslite-<version>.apk` on GitHub Releases is signed with the upload key.

**Store listing.** fdroidserver reads the listing from `fastlane/metadata/android/<locale>/` (the same files as the Play listing), then from `src/<flavor>/fastlane/metadata/android/<locale>/` for the build's flavors, which replaces any file of the same name. So `src/foss/fastlane/metadata/android/en-US/full_description.txt`, at the repository root, is the F-Droid description, without Pro, accounts or sync. It has to be at the root: fdroidserver only reads `src/<flavor>/fastlane` directly under the checkout, not `app/src/foss/fastlane`. See [All About Descriptions, Graphics, and Screenshots](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/) and `insert_localized_app_metadata` in [`fdroidserver/update.py`](https://gitlab.com/fdroid/fdroidserver/-/blob/master/fdroidserver/update.py).

**Adding the app** is a merge request on [fdroiddata](https://gitlab.com/fdroid/fdroiddata) with `metadata/com.gbros.tabslite.yml` (the maintainer's step). A starting point, to check with `fdroid lint` and `fdroid build` there:

```yaml
Categories:
  - Multimedia
License: Apache-2.0
WebSite: https://tabslite.com
SourceCode: https://github.com/More-Than-Solitaire/Tabs-Lite
IssueTracker: https://github.com/More-Than-Solitaire/Tabs-Lite/issues
Changelog: https://github.com/More-Than-Solitaire/Tabs-Lite/releases

AntiFeatures:
  NonFreeNet:
    en-US: Searches ultimate-guitar.com, and reads tabs, chord shapes and shared playlists from the tabslite.com API, whose server code isn't public.

RepoType: git
Repo: https://github.com/More-Than-Solitaire/Tabs-Lite.git

Builds:
  - versionName: 5.0.0
    versionCode: 5000
    commit: v5.0.0
    subdir: app
    gradle:
      - foss

AutoUpdateMode: Version
UpdateCheckMode: Tags ^v[0-9.]+$
CurrentVersion: 5.0.0
CurrentVersionCode: 5000
```

Use the first release that has the `foss` flavor for the build entry (5.0.0 above). With `UpdateCheckMode: Tags`, F-Droid adds a build for each new `v*` tag by reading `versionName` and `versionCode` from `app/build.gradle.kts`, so later releases need nothing else.

## Dependency updates

[`.github/dependabot.yml`](.github/dependabot.yml) opens weekly grouped PRs for GitHub Actions (which keeps the SHA-pinned actions current) and for Gradle dependencies in `gradle/libs.versions.toml`. The Sentry SDK and the Sentry Gradle plugin have a group of their own, so they're updated together.
