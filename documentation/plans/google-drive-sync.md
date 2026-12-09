<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Google Drive sync: the release that ships it

**Status (2026-12-08):** built and on `main`. Every build with its platform's keys offers Google Drive beside Dropbox,
and the publish workflows refuse to start without the keys, so **the next release ships it**. The design lives in the
code's own docs: `googleDrive/CLAUDE.md` (in `:data:source:remote:implementation`), the module's `CLAUDE.md`,
`:data:source:remote:api`'s `CLAUDE.md` (the `SyncFolder` contract), and `data/sync/implementation`'s (`run/`,
`connection/`, `shared/`). The full plan, with every decision, spike, and review, is this file at `c95eeaf34`
(`git show c95eeaf34:documentation/plans/google-drive-sync.md`).

Every live check is done (2026-12-08): sign-in on every platform, a token renewed, a removed grant answered as a
failed connection with the library kept (the web too), every two-device case on the desktop, the 3,000-song first
upload, a second Google account on Android (Connect asks which account since `e68c48195`; a rotation or a kill during
the consent ends connected or cancelled), and Drive links opened on Android, iOS, the desktop, and the web, from a
device connected to Dropbox and from one connected to nothing, and on the website's `/s/` page. Since 2026-12-09: the Google
account removed from an Android device while connected ends as a failed connection (it retried as the network for
good), and the library folder deleted for good while the desktop app that made it runs is made again and asks before
deleting the library (it failed until a restart). The docs, the store
listings in every language, the README, and the website's pages (its `drive-links` branch) name Google Drive beside
Dropbox.

Delete this plan and its `ROADMAP.md` entry once the release below is out.

## In the release that ships it

- **The website's `drive-links` branch** (`/s/` reads version 2 links, and the pages offer Google Drive) merged and
  deployed in the same release, or a Drive link opened there says "update Campfire" for good. Its `googleDriveKey`
  stays empty (no direct download) until the owner makes a key restricted to the site's address in the "Campfire
  Links" project.
- `prepare-release` as ever.
- **After the release**, the owner watches two Google Cloud pages for a week: the "Campfire Links" project's quota
  (shared-link downloads) and the "Campfire" project's error rate. Nothing in the app reports either.
