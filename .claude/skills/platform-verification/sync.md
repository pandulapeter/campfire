<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Live sync tests

**Every end-to-end sync test** (Dropbox, Google Drive, shared links, synced preferences, on every platform) **runs on
the owner's dedicated testing accounts, never on their own Dropbox, Google account, or library.** Which accounts those
are, and which browser profile holds them, is in Claude's memory on the owner's machine; without it, ask the owner.
Seed a test folder from the demo library or a copy of the owner's songs.

- **Consent**: before pressing Allow, read the account on the consent page (or open the provider's account page in the
  selected browser first): Claude in Chrome's browser labels are not stable, so pick the browser by the account it is
  signed in to, never by its label. A consent page expires in about five minutes; a subagent that reaches one stops
  with "tab open" so it can be clicked at once.
- **Desktop instances**: `createDistributable`, then start `Campfire.app/Contents/MacOS/Campfire` with
  `JAVA_TOOL_OPTIONS=-Duser.home=<scratch>/homes/X`, one home per device (on Windows `APPDATA` and `LOCALAPPDATA` set
  under it too, `desktop.md`). A temporary command-file driver (a
  `TestDriver.kt` in `app/desktop`, a `LaunchedEffect` beside the view model's, with a temporary
  `:data:source:remote:api` dependency) runs sync, stop, save, delete, connect, and disconnect and logs the sync
  controller's `syncState`. A temporary hook in `DesktopSyncAuthenticator.kt` writes the sign-in address to
  `<home>/driver/authurl` instead of opening the browser, to be opened in the test account's browser. Revert every
  hook with `git checkout`.
- **One consent for every home**: a PKCE consent through a local listener on `127.0.0.1:53682` gives an API token; the
  desktop homes get a `sync-credentials.json` built from that same grant (no consent each, since 53682 is one port),
  and one revoke (`auth/token/revoke`, with a home's own refreshed token) ends them all. Revoking Campfire under the
  provider's connected apps ends every token, a helper's included.
- **The API as a device**: a refresh token from a *test* home's `sync-credentials.json` and the app key from
  `local.properties`. The classifier refuses reading the owner's real credentials (`~/Library/Application
  Support/Campfire`): connect test homes, and never launch the real installation.
- **Snapshot and restore** a folder a test may damage: a fresh home with an empty library downloads the whole folder
  on its first run (hash it); restore by uploading through the API and comparing each file's Dropbox `content_hash`,
  looping until nothing differs (single uploads are rate limited; about five passes), then let another fresh home
  download it and diff the hashes.
- **Other platforms**: the Android emulator's Chrome and the web's localhost origin each sign in once; the Play
  emulator image has no root (seed through the UI). The iOS simulator's or an iPhone's consent needs the owner's
  hands; `devicectl` installs to and copies files from a connected iPhone.
- **Degraded networks without sudo**: a local Python proxy per app (normal, delayed, black hole, down, stalling).
- **Other apps' backups** (for importer tests) are made on the Play emulator once the owner has signed in to Google
  there; SongbookPro only shares exports (captured through the Campfire debug build and jdb).

## Dropbox, as measured

- The app folder is `Apps/Campfire Sync`; NFC and NFD spellings are one path; `.DS_Store` uploads are refused.
- Single deletes crawl at about one a second (write lock contention); `delete_batch` is **not atomic** and removes
  about seven files a second, so a device syncing mid-deletion can see under half gone, and a follower's writes get
  `429` busy during another device's batch deletion.
- An `update` upload with the revision of a file deleted since **writes** it (only a path re-added since conflicts).
- A deleted shared copy's link stays dead even after a re-upload at the same path, so Stop sharing everything ends
  real links for good: ask the owner first, and share again afterwards.
- A deletion naming a revision still deletes an edit that lands in the last half second before it (22 of 40 aimed
  `delete_batch` tries), its answer naming the old revision. `files/list_revisions` then lists the edit first, and
  `files/download` of `rev:<rev>` serves it. Two uploads expecting one revision never both won (0 of 20).
- `files/list_revisions` six at once is limited (10 s) after some hundred calls, then goes at about four a second.
- Listings were always current.
