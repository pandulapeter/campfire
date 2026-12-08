<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Google Drive sync: what remains

**Status (2026-12-08):** built and on `main`. Every build with its platform's keys offers Google Drive beside Dropbox,
and the publish workflows refuse to start without the keys, so **the next release ships it**. The design lives in the
code's own docs: `googleDrive/CLAUDE.md` (in `:data:source:remote:implementation`), the module's `CLAUDE.md`,
`:data:source:remote:api`'s `CLAUDE.md` (the `SyncFolder` contract), and `data/sync/implementation`'s (`run/`,
`connection/`, `shared/`). The full plan, with every decision, spike, and review, is this file at `c95eeaf34`
(`git show c95eeaf34:documentation/plans/google-drive-sync.md`).

Already verified live (2026-12-08, no need to repeat): sign-in on Android, iOS, desktop, and the web, each ending in a
completed run; a token past its hour renewed; the grant removed in the Google account answered as a failed connection
with the library kept (Android, iOS, desktop); and on the desktop every two-device case (one name created at once, one
song edited at once, an edit against a deletion in every order, a kill between an upload's create and its trash,
shares made at once, 300 songs deleted while the other device syncs, the library folder renamed, trashed, and
restored), the 3,000-song first upload (811 s), and the measurements Drive's documentation left open; and the web after
the removed grant, "Google Drive refused the connection." with the library kept.

Delete this plan and its `ROADMAP.md` entry once everything below is done.

## Working rules

- **Test accounts only**: the Google account `pandulagames@gmail.com` and the Dropbox account of the same address,
  never the owner's own accounts or library. The owner's Chrome profile signed in to the test account runs Claude in
  Chrome there (connect the extension in that profile; the owner's main profile is another browser). Consent pages and
  sign-ins are the owner's clicks: open the page and ask.
- **The grant was removed on 2026-12-08**, so every device (the emulator, the iOS simulator, the web origin, desktop
  homes) has to connect again before the steps below.
- **Desktop**: build `:app:desktop:createDistributable` in a worktree with the main checkout's `local.properties`
  copied in, start `Campfire.app/Contents/MacOS/Campfire` with `JAVA_TOOL_OPTIONS=-Duser.home=<scratch home>` (never
  the real library). A fresh home's first launch forgets credentials copied into it, so launch once, quit, then copy.
  To open the consent page in the test profile rather than the default browser, a temporary hook in
  `LoopbackRedirectListener.kt` can write the authorization URL to a file (`-Dcampfire.test.authUrlFile=<path>`);
  temporary hooks and drivers are never committed.
- **Android**: the `Medium_Phone` emulator (`ANDROID_SERIAL=emulator-5554`; the owner's phone may be attached too), the
  `.debug` build from a worktree with the keys (a build without them says "made without sync credentials"); breadcrumbs
  in `adb logcat -s System.out` and `no_backup/campfire.log` (`run-as`).
- **iOS**: the `xcodebuild` line in `app/ios/CLAUDE.md` with `-configuration Debug`, the iPhone 18 Pro simulator
  (window in `Xcode.app/Contents/Applications/DeviceHub.app`); breadcrumbs in the app container's
  `Library/Caches/campfire.log`.
- **Web**: `./gradlew :app:web:wasmJsBrowserDevelopmentRun` on `http://localhost:8080/` in the test profile.
- **The folder as a third device**: a scratch script over Drive's REST API with a desktop home's refresh token and the
  Desktop client's id and secret from `local.properties` (`campfire.googleDrive.desktopClientId` / `Secret`).

## 1. Live checks left

1. **Android with a second Google account**: add a second Google account on the emulator (the owner's step), then
   Connect Google Drive. Connect asks Identity Services' `authorize()` with no account pinned: check which account a
   silent answer names, that the consent lets the user pick, and that the stored account (shown as "Connected to Google
   Drive as …") is the one picked. Then once more with the activity rotated during the consent: it must end connected
   or cancelled, never waiting.
2. **Drive links opened everywhere**: connect one device to Drive and share a song and a setlist (the link starts
   `2.gdrive.`). Open each link on Android, iOS, desktop, and the web, from a device connected to Dropbox and from one
   connected to nothing: the import opens with the song, no Google account asked. Then from the website's `/s/` page
   (`../CampfireWebsite`, branch `drive-links`, served locally): it must offer opening in the app and the web app.
3. Optional, not blocking: what a listing's stale entry says after a trash (today's metadata or the old one). It was
   never reproduced in 177 tries with one OAuth client; Drive's spike saw it from another client. The code handles
   both.

Anything these turn up: reproduce it in a test over `FakeDrive` first and fix it if the fix is clear; an engine rule or
a product choice goes to the owner.

## 2. In the release that ships it

The docs, the store listings in every language, the README, and the website's pages (on its `drive-links` branch,
`ee19ccc`) already name Google Drive beside Dropbox. Left for the release:

- **The website's `drive-links` branch** (`/s/` reads version 2 links, and the pages offer Google Drive) merged and
  deployed in the same release, or a Drive link opened there says "update Campfire" for good. Its `googleDriveKey`
  stays empty (no direct download) until the owner makes a key restricted to the site's address in the "Campfire
  Links" project. Its support page says to remove "Campfire" from the Google account's third-party connections: if the
  consent screen shows another name, use that one.
- `prepare-release` as ever.
- **After the release**, the owner watches two Google Cloud pages for a week: the "Campfire Links" project's quota
  (shared-link downloads) and the "Campfire" project's error rate. Nothing in the app reports either.
