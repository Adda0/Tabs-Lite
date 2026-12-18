# Privacy notice

Last updated December 18, 2026.

This notice applies to this free software fork of Tabs Lite. It does not describe the original
project's full edition, website, or iOS app.

## Accounts and payments

The app does not offer accounts, sign-in, paid features, or in-app purchases. It does not use
Firebase, Google sign-in, Play Billing, Google Cast, or Sentry. It sends no crash reports,
diagnostic logs, performance measurements, or usage statistics.

Favorites, playlists, song files you choose to import, notes, personal ratings, play history,
transpositions and other playing settings, and tabs you create or edit are stored on your device.
They are not uploaded to an account. Removing a song folder or deleting the app does not delete
your own song files. Uninstalling the app deletes its app-private database unless Android's backup
or another backup you made restores it.

## Network access

The app requests only data needed for the feature you use:

- **ultimate-guitar.com** for search, search suggestions, and popular tabs, as described by that
  service's own terms and privacy policy;
- **tabslite.com** for public tab and song data, chord shapes, and shared playlists that you open;
- **a public songbook site** (plnyzpevnik.cz, velkyzpevnik.cz, kytaristka.cz, supermusic.cz, or
  zpevnik.wz.cz) when you search that source or open one of its songs.

Those services receive your IP address and the requests made, such as a search phrase, song or tab
ID, or chord name. No Tabs Lite account ID, advertising identifier, contact list, or contents of
your local song folder is sent with these requests. Downloaded tabs are cached in the app's local
database.

## Local song files and exports

Song folders are read and written only after you select them through Android's file picker. A rescan
reads song files and the `rhythms.txt` and `chords.txt` tables in those folders. If you save tabs as
song files or edit their favorite keys, autoscroll speed, or tags, the app writes those files in the
selected folder. Exported playlists and app-data JSON are written only to a destination you choose.
These files remain on your device or wherever you copy them.

## Feedback

Feedback opens your email application instead of being submitted to a tracking or diagnostics
service. Your email provider and the recipient receive the message, any email address you supply,
and whatever information you choose to include. Nothing is sent automatically.

## Children's privacy

The app is not directed at children and does not knowingly collect personal information from them.

## Changes and contact

Changes to this notice are recorded in the repository. Questions about this fork's privacy behavior
can be raised through its issue tracker.
