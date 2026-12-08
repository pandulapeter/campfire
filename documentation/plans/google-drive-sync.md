<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Google Drive sync

**Status:** third draft, 2026-12-06, checked against Google's documentation as it read that day; each step below says
what of it is built. **Done** (2026-12-07): Phase 0 (every spike passed), Phase 1 (E1, E2), D1 (but the provider joining
`SyncProviders`), D3, D4, D5, D6's copies and links (its download address is P3's), D7's `FakeDrive`, `DriveListing`,
per-call, and engine suites, D2's seam and its credentials fixture (`upgrade-5.8.2`), every owner step, and a review of
all of it ("Review, 2026-12-07" below). **2026-12-08:** D2 (sign-in on every platform, the token sources, the wiring),
D8's sign-in docs, the restored library's merge, the simulation by hand over 50,000 seeds, P2 (the picker, switching,
O6, and the strings; three choices in it for the owner to check), and P3 (the format, opening a Drive link, the
registry's fields, the import's memory, the website's page on a branch, and, with open questions 1 and 2 decided and
built, making Drive links). **2026-12-08, the owner's call:** no switch any more; like Dropbox, the provider is in
`SyncProviders` wherever the build has its platform's keys, and the publish workflows require them (D1, P4), so **the
next release ships Google Drive**. **Left:** Phase 4; D2's sign-in has never run live (Phase 4).

**Goal:** Google Drive as a second sync provider beside Dropbox, the user picking one. Sync, the synced preferences,
and shared links, on Android, iOS, desktop, and the web.

**The bar** (owner's ruling, 2026-11-17): no sync option that lacks a Dropbox feature on any platform. So the spikes
below are gates, not preferences: where one fails, the plan stops and the question goes back to the owner; nothing is
shipped "without links" or "without the web" on the executing agent's own judgment. The second bar is this plan's own:
**no path on which a saved version of a song exists nowhere but in a trash or a history.** Every design choice below
that looks heavier than Dropbox's is there for that.

## What changed since the second draft

Read this first if you knew the second draft; four of its foundations were wrong.

1. **Drive no longer lets a revision be downloaded unless it was marked Keep Forever** (403
   `download_restricted_for_revision`). The second draft's "detect and recover" upload fetched the overwritten
   revision's bytes, so it cannot work. This draft never overwrites: every write of a library file or folder document
   creates a new file (see "Versions are files").
2. **Revoking a Google token ends the grant for every client of the project**, so a Disconnect that revokes would
   disconnect the user's other devices. Disconnect only forgets, on every platform.
3. **The second draft's delete could destroy an edit** (compare, then trash, with another device's edit landing in
   between; that device then reads the trashed file as a deletion and deletes its own copy). Solved by the design in 1
   and a checked trash.
4. **Folder documents had no design.** "The same as files" would have saved the other device's `shared-links.json` as a
   numbered copy nothing reads, losing registry entries and preference edits silently.

Also new: the engine asks the folder before deleting locally (E1, the "known limit" of `sync/run/CLAUDE.md` closed);
duplicates are judged by the folded name; `restoreDeleted`, `hasSharedFile`, and `download`'s size bound are designed;
the code facts are corrected (16 string keys in 15 languages, a `files` collection, per-build redirect schemes, debug
builds as separate apps); and the test strategy runs the engine's own simulation over the real provider.

## Decisions for the owner

**Answered** (2026-12-07): the owner accepted every recommendation below, O1–O6. O1 still stops the plan if S3 shows
Google refusing the embedded secret.

| # | Decision | Recommendation | Needed by |
|---|---|---|---|
| O1 | **The web build needs the Web client's secret in its bundle** (S3). Google's token endpoint refuses a code exchange without one for Web clients, PKCE or not, and its own guidance wants a backend. The only sanctioned backend-less model gives one-hour tokens renewed through a popup on a tap, which is not sync. | Embed it, as the desktop's is embedded. A stolen secret completes exchanges only for codes sent to the registered redirects, and PKCE still binds the code to the tab that asked. If S3 shows Google refusing even that, Drive has no web build, which the bar forbids: stop and decide. | Phase 2 |
| O2 | **`drive.file` sees only what Campfire made.** A file the user drops into the Campfire folder through Drive's website or Drive for desktop is invisible to the app, and a song edited there by an editor that saves through a rename (a new file, the old one trashed) disappears from Campfire on every device (it stays in Drive). Dropbox's app folder takes outside files and edits. The alternative is the full `drive` scope, a restricted scope with a yearly paid security assessment. | Accept, and say it in the support page (only there, the owner's call 2026-12-08: no line in the app): the folder in Drive is Campfire's own, a backup to look at, not a place to add or edit songs. | Phase 3 |
| O3 | **Android without Google Play services has no Drive** (Google ended custom-scheme redirects for Android clients; Identity Services is the only path). The provider is not offered there. | Accept: the same devices have no Play Store either. | Phase 2 |
| O4 | **Every edit leaves the replaced version in Drive's trash** for 30 days (Google empties it), since a version is a file. The trash of a busy user shows many `artist-title.cho` entries. | Accept: it is the safety net Dropbox's history is, and songs are a few kilobytes. Deleting for good instead would save the clutter and lose the net. | Phase 2 |
| O5 | **Change latency**: Drive has no long poll without a server, so another device's change arrives within 30 s in front, not at once. | Accept. | Phase 2 |
| O6 | **A moved library note outlives the move.** `library-moved.json` is never deleted, so moving back to a folder left earlier (Dropbox → Drive, months later Drive → Dropbox) shows every device that connects there, the mover first, "another device moved this library" with the old date, once per connection until "Keep syncing here". | A device that arrived from a move, or disconnected while showing the notice, takes the note it finds where it connects as dismissed (a flag file beside the index, read under the run lock before Connected; no remote write, no clock). Build it with P2's move, before the release that offers two services. | Phase 3 |

## Owner steps (nobody else can do these; start now, verification takes days)

**Done** (2026-12-07), step 5's Actions secrets included. The test accounts are the owner's dedicated testing Google
account (signed in on the `Medium_Phone` emulator) and a Dropbox account of its own: every live sync test, on every
platform and for both providers, runs on those, never on the owner's own accounts and library (seed them from the demo
library or a copy of the owner's songs). Project `campfire-517007` ("Campfire"):
consent screen In production with `drive.file` alone, branding verified, the privacy policy naming Google Drive with
the Limited Use sentence. Six OAuth clients: Desktop, iOS, Web, and Android three times, since Play re-signs the app:
`com.pandulapeter.campfire` with Play's app signing key (SHA-1 `B1:8E:F6:03:38:FF:17:97:09:F4:63:5B:40:F3:7E:9C:00:3C:C0:EC`,
what Play installs carry) and with the release keystore's (the upload key, `F5:10:…`, for builds installed
from elsewhere), and `.debug` with the committed debug keystore's. Project `campfire-links` ("Campfire Links"): the
Drive API and one key restricted to it (no referrer key yet). The values are in the owner's `local.properties`.

1. A Google Cloud project "Campfire": Drive API enabled; OAuth consent screen External, audience **In production**
   (Testing kills refresh tokens after 7 days); scope `drive.file` **only** (no `openid`, `email`, `profile`:
   `about.get` gives the account under `drive.file`, and a single scope leaves no checkbox to untick on the consent
   page). `drive.file` is non-sensitive: no user cap, no warning page, no demo video.
2. Brand verification, or the consent page shows no app name: the domain verified in Search Console, a homepage on
   `campfire-songbook.com` describing the app and linking the privacy policy, the policy naming Google Drive and
   carrying the Limited Use sentence of the Google API Services User Data Policy.
3. OAuth clients in that project (one grant covers all of them; a client unused for six months is deleted by Google
   after an e-mail, and a secret is shown once, so store it at creation):
   - **iOS**, bundle `com.pandulapeter.campfire`. The debug app uses the same client: the callback scheme is the
     session's, registered nowhere.
   - **Desktop app**, with its secret.
   - **Android**, twice: `com.pandulapeter.campfire` with the SHA-1 of the certificate installed builds carry (check
     Play Console → App integrity; the release is an APK signed with the release keystore), and
     `com.pandulapeter.campfire.debug` with the committed debug keystore's. Identity Services matches by package and
     certificate; no id is put in the app.
   - **Web application**, with its secret; redirect URIs `https://campfire-songbook.com/app/` and
     `http://localhost:8080/`, and the same two as JavaScript origins.
4. A **second project, "Campfire Links"**, Drive API enabled, holding only an API key restricted to the Drive API.
   Shared-link downloads spend this project's quota, so a link that goes viral or is abused cannot take sync down (S4
   confirms a key of another project reads the file). An API key takes one kind of application restriction, and there
   is none for desktop apps, so the apps' key has the API restriction only; a second key restricted to the
   `campfire-songbook.com` referrer may serve the web build.
5. The values into `local.properties` and the repository's Actions secrets (D1 names them), and a test Google account
   signed in on the Android emulator and in the Chrome the agent drives.

## Drive, as documented on 2026-12-06

What the design rests on. **C** = Google's documentation says so; **R** = reported or probed, not documented; **U** =
unknown, measured by a spike before it is relied on.

| Fact | |
|---|---|
| v3 has no ETag, `If-Match`, or any precondition on `files.update`; `version` cannot be one. | C |
| A non-head revision downloads only if marked Keep Forever (≤ 200 a file); otherwise 403. **Measured 2026-12-07: every
revision of a file downloaded, `keepForever` false.** The design does not rely on either answer (see Spike results). | C / R |
| `headRevisionId` and the checksums change with content only; rename, sharing, and `appProperties` do not move them. | C |
| `sha256Checksum` is "if available"; a few files lack it. Whether the upload's answer already carries it. | C / U |
| `files.generateIds` (≤ 1,000 a call); a create repeating a used id answers 409 and makes nothing. | C |
| `files.list`: `pageSize` ≤ 1,000; `incompleteSearch`; `appProperties has {…}` and `'<id>' in parents` queries. | C |
| `files.list` right after a write: no promise. An `or` of two parents has returned nothing (rclone works around it). | U / R |
| `changes.list` takes `drive.file`; page tokens do not expire; a trash is a change with `file.trashed`, `removed` is deletion or lost access. Whether it shows only the app's files, and how soon. | C / U |
| No push without a server (`changes.watch` needs a webhook, Workspace Events needs Pub/Sub). | C |
| Uploads: `multipart` ≤ 5 MB with metadata, `resumable` above; both answer CORS. | C / R |
| Trash is emptied after 30 days; `files.delete` is permanent; only the owner trashes. | C |
| Quota: 325,000 units a minute per user, 1,000,000 per project; get 5, list and `changes.list` 100, create/update/delete 50, download 200. 403 `userRateLimitExceeded`, 403 or 429 `rateLimitExceeded`, and 5xx ask for backoff. The free tier is never billed. | C |
| A grant belongs to the project: one client's consent covers the others. `drive.file` files are very likely the project's too. | C / U |
| iOS clients: reversed-client-id redirect, no secret, a refresh token always. | C |
| Android clients: no custom scheme, no loopback; `AuthorizationClient.authorize()` (`play-services-auth` 22.0.0) answers a one-hour token silently once granted, from a `Context`, or a `PendingIntent` to show. Exchanging its server code on the device is against Google's policy. | C |
| Desktop clients: loopback on any port; the secret is "optional" in the docs and required in practice. | C / R |
| Web clients: the code exchange needs the secret; the token endpoint answers CORS. | R |
| Revocation ends every scope for every client of the project. The revoke endpoint answers CORS though the docs deny it. | C / R |
| Refresh tokens: 100 per account per client (the oldest dies silently), dead after six months unused. | C |
| Anonymous `files/<id>?alt=media&key=` for an `anyone` file works and answers CORS; `permissions.create(anyone)` repeated answers the same `anyoneWithLink`. | R |
| A Workspace admin can block Drive apps (`domainPolicy` 403) or public links (400 `invalidSharingRequest`). | C |

## The design in one page

Drive differs from Dropbox in four ways, and the provider absorbs all four so that the engine's rules hold unchanged.

1. **Files have ids, and names repeat.** The provider resolves names in `list`, by the folded name
   (`LibraryFiles.identityKey`), and the engine never sees two files under one key.
2. **No compare-and-swap.** So nothing is ever overwritten: **versions are files**.
3. **Listings make no promise.** So no absence is acted on unconfirmed (E1), and the provider overlays its own recent
   writes.
4. **No long poll.** A 30 s poll of the change feed while in front.

### Versions are files

- A library file or folder document, once created, is never written again by Campfire. An edit **creates a new file**
  under the same name, marked `appProperties.replaces = <old id>`, and then **trashes the old one** in one metadata
  call that also marks it `supersededBy = <new id>`.
- The revision the engine stores is `<fileId>:<headRevisionId>`: opaque to the engine, and it carries the id, so an
  upload, a deletion, and E1's question address exactly the version the device knew, whatever the name maps to now. The
  head is in it because a writer outside Campfire may still change a file in place.
- **At every instant every version is a live file or a trashed one that a newer live file replaced.** A crash between
  the create and the trash leaves two live files, the newer naming the older, and any device's next `list` finishes the
  trash.
- **Two devices writing at once make two live files under one name**, both replacing the same one. `list` keeps both:
  the older keeps the name, the other is renamed to the engine's next numbered copy. That is the outcome of the
  engine's own conflict, reached without a lock.
- **A deletion racing an edit cannot destroy the edit**: the edit is another file. The deleter trashes the version it
  knew; the new one stands, and the deleter's next run downloads it (an edit beats a deletion).
- **Shared copies are the one exception**: a link is the file's id, so a copy is updated in place (`files.update`). A
  clobber there is harmless, since every device builds the same copy from the same library.

## Phase 0: spikes

Throwaway scripts in the scratchpad (Python or curl against the REST API, tokens from a loopback consent with the
desktop client; the owner clicks the consent). Never committed. **Under `drive.file` a script can touch nothing in the
account but what it made**; still, run them on the test Google account, never the owner's own, and delete the spike's
folder afterwards. Record
each answer in this file's table above (U → measured, with the date) before Phase 1.

| # | Question | Decides | Gate |
|---|---|---|---|
| S1 | A file created through the desktop client: is it in `files.list` and `changes.list` for the iOS, web, and Android clients of the project? Does the feed show only the app's files? Does `about.get(fields=user)` answer under `drive.file` alone? | Whether Drive works across platforms at all. | **Stop if no.** |
| S2 | iOS: code + PKCE through `ASWebAuthenticationSession` with `com.googleusercontent.apps.<id>:/oauth2redirect`, no SDK, from both bundle ids: a refresh token? | D2's iOS path (documented; this confirms the debug app too). | Stop if no. |
| S3 | Web: code + PKCE with the Web client and its secret, exchanged and renewed by `fetch` from `http://localhost:8080`: accepted, with CORS, `access_type=offline` and `prompt=consent` giving a refresh token every time? And without the secret? | O1. | Owner (O1). |
| S4 | Anonymous `GET https://www.googleapis.com/drive/v3/files/<id>?alt=media&key=<key of the Links project>` for an `anyone`/`reader` file of the main project: the bytes, from `fetch` on another origin and from curl; no `resourceKey` on a new file; 404 at once after `files.delete`; the same permission from a repeated `permissions.create`; the answer for a 24 MiB zip (no interstitial). | D6, P3. | **Stop if no.** |
| S5 | Android (emulator, debug app): `authorize()` from the application `Context` with no activity in front, after the grant: silent? With two Google accounts on the device, does `setAccount` pin the one connected? What comes back after the user removes the grant in their Google account, and on an image without Play services? | D2's Android path. | Stop if silent renewal fails. |
| S6 | Consistency, 200 trials each, a second client asking right after the first writes: a single-parent `files.list` after a create, a trash, a rename, and a move; the `appProperties` folder query after a create; `changes.list` after each. How stale, how often, for how long? | The overlay's window (D4), the folder lookup (D3), E1's worth. Nothing gates: the design assumes the worst. | Measure. |
| S7 | The calls the design leans on: `files.update(trashed=true, fields=headRevisionId,…)` answers the head; a create with a used id is 409; a create into a trashed folder; an update of a trashed file; `files.update` of content answering `headRevisionId` and `sha256Checksum`; a multipart create answering `sha256Checksum`. | D4's request shapes. | Adjust D4. |
| S8 | Revoke one refresh token: does a second device's token die? | D2's Disconnect (documented yes). | Confirms "never revoke". |
| S9 | Rate: 3,000 small creates at the engine's six transfers at once, then 3,000 trashes: which refusals, what sustained rate, how long? | The error mapper, D4's pace, whether a first upload of a large library is bearable (compare Dropbox's). | Measure. |

### Spike results (2026-12-07, test account, scripts in a scratchpad, never committed)

- **S1 passes** for the Desktop, Web, and iOS clients: a file one makes is in the others' single-parent listing, `files.get`,
  `changes.list`, and the `appProperties` folder search; `about.get` answers the same `permissionId` and the email under
  `drive.file` alone. The feed showed only the app's own files. Android is S5.
- **S2**: Google's side passes (code through `com.googleusercontent.apps.<id>:/oauth2redirect`, no secret, a refresh
  token). `ASWebAuthenticationSession` itself is checked in the simulator with D2.
- **S3 passes** with O1: the code exchange without the secret is 400 `client_secret is missing`; with it, 200, a refresh
  token (`prompt=consent`), and CORS answered for `http://localhost:8080` on the token and revoke endpoints.
- **S4 passes**: `files/<id>?alt=media&key=<Links key>` answers the bytes and CORS (`Origin` echoed) for a 14-byte and a
  24 MiB zip (resumable upload; 5 s), no `resourceKey` on new files, a repeated `permissions.create(anyone)` answers the
  same `anyoneWithLink`, 404 at once after `files.delete`, 403 without a key.
- **S5 passes** (emulator, debug package and key, `play-services-auth` 22.0.0): before consent `authorize()` from the
  application `Context` asks for a resolution; after it, it answers a token silently, also after `clearToken`. The
  result names no account: pin `setAccount` with the email from `about.get`. Not yet measured, left for D2: two accounts
  on a device, the grant removed (the S8 revoke ended it), an image without Play services.
- **S6** (200 trials each, a second client reading right after the first writes, six at a time): listings were current
  at once after a create and a rename, and the folder search after a create. After a **trash** the file was still
  listed in 149 of 200 (1–8 s); after a **move** the old parent still listed it in 6 of 200, twice for over 30 s. The
  feed lagged a create or rename by 1–7 s in 196 of 200, a trash in 84 of 200. So: E1 and D4's overlay are needed; the
  overlay keeps its ten minutes.
- **S7, as designed**: a create repeating a generated id is 409 `fileIdInUse`; `headRevisionId` and `sha256Checksum`
  are in a multipart create's and a content update's answer; rename and `appProperties` keep the head; a trash answers
  the head and takes `appProperties` in the same call; a trashed file accepts a content update and stays trashed; a
  create into a trashed folder succeeds (the file itself untrashed). **Not as documented**: old revisions downloaded
  (the facts table). The owner kept "versions are files" (2026-12-07): it is the only design whose safety does not rest
  on that undocumented answer, as Drive still has no precondition on `files.update`.
- **S8**: revoking the Web client's refresh token made the Desktop and iOS clients' refresh tokens `invalid_grant`
  within 5 s. Disconnect never revokes.
- **S9**: 3,000 creates at six at a time took 736 s (4.1/s), 3,000 trashes 375 s (8.0/s), with no refusal at all. A
  first upload of 3,000 songs takes about twelve minutes.

## Phase 1: the engine, before any Drive code

Both steps are engine work with Dropbox still the only provider, landed and tested on their own.

### E1. Ask before deleting here

**Done** (2026-12-06): `SyncFolder.stillHolds`, the engine's `run/AbsenceCheck.kt`, `SyncEngineAbsenceTest`, and the
simulation killing falsified runs on every other pair of seeds (30,000 seeds by hand). What follows is the design as
built.

The limit `sync/run/CLAUDE.md` names: a file the listing leaves out is deleted here; killed before the index is saved,
the next run reads that as this device's own deletion and deletes the folder's copy. The same doc's deletion guard lets
a short listing through while under half the documents are missing. Close both, as that doc proposes:

- `SyncFolder.stillHolds(files: List<RemoteDeletion>): Set<RemoteDeletion>`, defaulting to none without a request ("a
  service whose listings are whole", Dropbox's). The KDoc carries the contract: asked about files the last listing
  left out, by the revision the caller last knew; a file answered is in the folder now.
- The engine calls it once per pass with every local deletion the plan holds (documents and content files), **before
  the deletion guard counts** and before anything is deleted. What is answered leaves the plan for this pass and is
  logged by count (a breadcrumb, no names); the next run's listing settles it. So a wrong listing raises no question
  and deletes nothing.
- `FakeSyncProvider` answers it truthfully when asked to (`confirmsAbsences`), and `SyncSimulation` then **does** kill
  runs whose listing it falsified, with that provider: the exclusion at `SyncSimulation.kt` (partial listing never with
  `KILLED`) stays only for the provider that does not confirm. `run/CLAUDE.md`'s "Known limit" is rewritten to say
  which providers it remains for (those whose listings are whole).
- Tests: a `SyncEngine` case (a listing leaving out a file the folder holds deletes nothing and asks nothing; one
  leaving out a whole collection likewise), and the simulation by hand with many seeds, as its CLAUDE.md asks.
- Live (2026-12-08), 2,700 absences took ~3 minutes before the guard asked, and again after the answer. Both are counted
  on screen ("Checking 120 of 2,700 files…"); the second is kept, since the answer may come hours later and a file
  re-created meanwhile, left out by a lagging listing, would be deleted here on a reused answer.

### E2. One provider at a time, made explicit

**Done** (2026-12-06): both tests below, and the fix they called for in the UI: Settings' Connect on a
`ConnectionFailed` account now uses its own provider (`providerToConnect`), so P2's bullet on it is done too.

Already true in the code, relied on below, and worth a test each where there is none:

- The index key is `<providerId>:<account id>` (`index/SyncAccountKey.kt`), and an index of another key is ignored and
  reset, the mirror and journal with it. A `TwoDeviceSyncTest` case: a device that switched providers joins a folder
  already holding its songs, and ends with one of each (hashes equal, nothing copied).
- `SyncCredentialsDocument` holds one provider's tokens, so finishing provider B's authorization replaces A's. The UI
  never offers B while A's credentials are stored (P2), and a `SyncConnectionManagerProvidersTest` case pins that a
  `ConnectionFailed` account's reconnect is asked of its own provider.

## Phase 2: the provider (`:data:source:remote:implementation`, package `googleDrive/`)

A package beside `dropbox/`, over the provider core (`auth/`, `network/`, `crypto/`), which stays free of it
(`check_sync_seams.py`). Small files, one concern each, as `dropbox/` is laid out. `SyncProviderId.GOOGLE_DRIVE =
SyncProviderId("googleDrive")` beside `DROPBOX` in `:data:model`.

### D1. Build keys

**Done** (2026-12-07): the per-platform `generateGoogleDriveKeys*` tasks, `GoogleDriveKeys.kt` (`decodeBuildKey`,
`isComplete`), and the publish workflows. **Done with D2** (2026-12-08): the provider joins `SyncProviders` after
Dropbox where `isComplete` and, on Android, Play services answer (`isGoogleDriveOffered`). A `campfire.googleDrive.offered`
switch kept it out of every build for a day; the owner removed it (2026-12-08), so Drive works as Dropbox does: a build
with the keys offers it, one without them does not, and the publish workflows refuse to start without them.

- Properties, each defaulting to empty in `gradle.properties`: `campfire.googleDrive.iosClientId`,
  `.desktopClientId`, `.desktopClientSecret`, `.webClientId`, `.webClientSecret`, `.apiKey`, and `.webApiKey` (empty
  means the web uses `.apiKey`). Android needs none.
- `generateRemoteConfiguration` writes into `commonMain` today, which would put the desktop's and the web's secrets
  into every platform's binary. Generate the Drive client per platform instead (a second generated file in each
  platform source set, behind one `expect`), so a binary carries only its own client; the API key is common.
- **Write the secrets and the keys encoded** (not as their literal text) in the generated source, and decode at use:
  the web bundle and the website are in public repositories, where secret scanners match the literal forms and report
  them to Google. They are public by design; the encoding only keeps a scanner from "revoking a leak".
- The provider joins `SyncProviders` only where its platform's values are present (and, on Android, where Play
  services answer), as Dropbox joins by its key. A fork or a debug build without them looks as today.
- CI: the six `publish-<platform>.yml` workflows (`publish-all.yml` hands its secrets on) map the new secrets through `env:` and `write_local_properties.py`; they are
  not added to `require_secrets.py` until the release that turns Drive on (P4), so releases before it build without.

### D2. Sign-in

**Built** (2026-12-08), everything below, tested by unit tests and compiles only: no sign-in has run live (Phase 4,
whose consent clicks are the owner's). As built:

- `OAuthRedirectConfiguration` gained a `path` (`uri` is `scheme:/path` without a host), and `SyncConnection.redirect`
  is nullable: null is the native path, with `nativeScopes`, `SyncAuthenticator.authorizeNatively` (answering
  `AuthorizationOutcome.Granted(accessToken, grantedScopes)`), and `SyncConnection.completeNativeAuthorization`. Both
  ways end in the connection manager's `AuthorizationCompletion` (moved out of `SyncConnectionManager`, which was at
  its size limit), so every state of `connection/CLAUDE.md` holds for the native path; it writes no pending
  authorization.
- Redirects (`googleDriveRedirect`): iOS `com.googleusercontent.apps.<id>:/oauth2redirect` (the reversed client id),
  the desktop port 0, the web its page; Android none. The secret is sent on the desktop and the web, none on iOS.
- Token sources (`auth/AccessTokens`): `OAuthTokens`, and `PlatformTokens` over `PlatformAuthorization` (Android's
  `PlayServicesAuthorization`, a no-op elsewhere): in memory, the account pinned by the stored email, renewed at 45
  minutes or once after a 401 (`clearToken` first), a resolution during a run `SyncAuthorizationException`, any failure
  of Play services `SyncNetworkException`. A native connection is the stored account (email and id), no refresh token.
- Android: the consent's `PendingIntent` goes to the activity (`syncConsentRequests`, launched with
  `StartIntentSenderForResult`) and comes back through `onSyncConsentResult`; `play-services-auth` 22.0.0 and what it
  brings (Base, Auth Base, Auth API Phone, FIDO, kotlinx-coroutines-play-services) are credited.
- The two review bullets: `about.get` at sign-in goes through the retrying transport (a rate limit is waited out), and
  a connection made or ended forgets the generated ids, the folder view's folders, names, and ids seen, the overlay,
  and Android's cached token.

The text below is the design it was built from.

**The seam: done** (2026-12-06). `SyncConnection.redirect` (`OAuthRedirectConfiguration`, now in the api) is the
provider's own, handed to `prepareRedirectUri` and `authorize` by `SyncConnectionManager.connect`; no authenticator
holds one, and a `desktopPort` of 0 listens on a port the system picks, named in the URI. Two gaps for Drive: `uri` is
always `scheme://host`, which cannot say iOS's `com.googleusercontent.apps.<id>:/oauth2redirect` (extend it with a path),
and `redirect` is not nullable, which Android's native path (no redirect) must change.

**Built ahead in `GoogleDriveSyncProvider`:** the authorization URL, the exchange with or without a secret, the scope
check, the account from `about.get` (asked before anything is stored, so no account is ever saved without its id), a
disconnect that forgets, and `SyncCredentialsDocument.extras`, with its fixture (`upgrade-5.8.2`,
`SyncCredentialsUpgradeFrom582Test`). Left: every
authenticator path, the redirect's path and nullability, Android's native path, the token sources, the wiring, and
this step's tests. The redirects per platform:

| Platform | Dropbox (unchanged) | Google Drive |
|---|---|---|
| iOS | `campfire://oauth` | `com.googleusercontent.apps.<id>:/oauth2redirect`, as the session's `callbackURLScheme`; nothing in `Info.plist` |
| Desktop | `http://127.0.0.1:53682` | `http://127.0.0.1:<any free port>` (the listener already reports `socket.localPort`; port 0) |
| Web | the page's address | the page's address |
| Android | `campfire[-debug]://oauth` | none: no browser, no redirect |

- **iOS, desktop, web**: Dropbox's code path. The authorization URL carries `scope=…/auth/drive.file`,
  `access_type=offline`, `prompt=consent` (without it a Web client's second consent brings no refresh token), the
  state, and the PKCE challenge. The exchange and `OAuthTokens`' renewals carry the secret on desktop and web, none on
  iOS. **Check the `scope` the token answer names**: without `drive.file` in it the connection fails with a message,
  never stored.
- **Android**: Identity Services' `AuthorizationClient` (`play-services-auth`, credited as the root `CLAUDE.md`'s Build
  section says, transitive artifacts included).
  - The flow has no redirect, no code, and no refresh token, and `SyncConnectionManager.connect` is built around all
    three (`buildAuthorizationRequest` → pending → `authorize` → `completePendingAuthorization` parsing `code` and
    `state`). Add the native path as a variant of that flow, not beside it: the provider's authorization request says
    "ask the platform" instead of naming a URL, the Android authenticator answers it by running `authorize()` (showing
    its `PendingIntent` through the activity when there is a resolution), and the provider completes by asking the
    account. Connecting, backing out, Cancel, and "another account resets the index" then run through the code and the
    tests they have. Read `connection/CLAUDE.md` first; every state it lists must hold for this path.
  - The consent comes back as an activity result. The authenticator holds only the application `Context` today; the
    shell hands results in as it hands the redirect in (`onSyncRedirectReceived`). After process death during the
    consent nothing is restored: the user taps Connect again, and it is silent, the grant standing. Say so in
    `app/android/CLAUDE.md`.
  - Tokens: the provider core gets a token source the transport asks (today always `OAuthTokens`): the refresh-token
    one, and Android's, which calls `authorize()` with the connected account pinned (`setAccount`) for a token when the
    last is within a few minutes of its hour or was refused (`clearToken` first, then once more, as the 401 rule for
    every provider says). A run outlasting the hour renews in the middle, inside the provider.
  - A renewal that answers a resolution during a run (the grant gone, the account removed) is
    `SyncAuthorizationException`: `ConnectionFailed`, the index kept, Connect showing the consent. Nothing else maps to
    it: Play services busy or updating is `SyncNetworkException`, retried.
  - `isConnected` / `storedAccount` rest on the stored account for this path, not on a refresh token.
- **Account**: `about.get(fields=user(permissionId,displayName,emailAddress))`; `permissionId` is the account id.
- **Disconnect forgets and never revokes** (S8): the credentials go, the token cache is cleared on Android
  (`clearToken`, never `revokeAccess`), and `disconnect()` answers no revocation. The Disconnect confirmation need not
  say so; the support page does (remove Campfire under the Google account's third-party access to end it everywhere).
- **Stored**: the credentials document gains a defaulted `extras: Map<String, String>` (D3's folder ids, Android's
  account). A stored-format change: an `upgrade-<last tag>` fixture written by a worktree at that tag and a test
  reading it, as `data/CLAUDE.md` rules and `SyncCredentialsUpgradeFrom550Test` shows.
- Tests: the authorization URL's parameters; the exchange with and without a secret; the scope check; any-port
  loopback (`DesktopSyncAuthenticatorTest`); the native path through `SyncConnectionManager` with a fake authenticator
  (connect, back out, cancel, another account); disconnect sending no request.

### D3. The folders

**Done** (2026-12-07): `DriveFolders`, tested in `GoogleDriveFoldersTest`.

- **Layout**: a visible `Campfire Sync` folder in My Drive (Dropbox's app folder's name, the owner's call 2026-12-08) holding `songs/`, `setlists/`, `files/` (one per
  `SyncCollection`, named by its `id`), `shared/`, and the documents `preferences.json`, `shared-links.json`, and
  `library-moved.json` (any other a later version writes: documents are read by name, only when listed). Every
  folder carries `appProperties.campfire = library | <collection id> | shared`, so it is found by that, renamed or
  moved or not. Files are created with an explicit `mimeType` (`text/plain` for documents and songs,
  `application/octet-stream` otherwise) and never a Google Workspace type, so nothing is converted.
- **Finding them**, at the start of every `list`:
  1. The ids in the credentials' `extras`, each confirmed by `files.get` (by id: not a search). A trashed or missing
     folder is not there.
  2. The search `appProperties has { key='campfire' and value='library' } and trashed = false` and, per library found,
     one single-parent listing of its folders (never an `or` of parents).
  3. The folders are the union of 1 and 2. None at all: create the library and its folders, and store the ids.
- **Several folders for one role are one folder.** Two devices connecting together, or a search that lagged, make
  duplicates. The provider reads the union of all of them, writes into the oldest (`createdTime`, then id), and tidies:
  it moves the others' children into the oldest (`addParents` / `removeParents`, idempotent, ids unchanged; a collection
  folder that is written into but sits in a duplicate library moves too, or that library would never empty) and trashes
  a duplicate only where a listing already showed it empty, it is still empty when asked again just before, **and the
  newest file the listing saw is a day newer than it** (Drive's own times, never the device's clock), so a device still
  writing into it under an id it resolved before the merge is still read. Names doubled by a merge are D4's duplicates.
- **A library trashed by the user in Drive** is no library: a new one is made, the listing is empty, E1 finds every
  indexed file gone, and the deletion guard asks, as it does when Dropbox's folder is deleted. Restored later, it is a
  duplicate and merges. **Measured 2026-12-08 (Phase 4), not as assumed:** untrashing a folder untrashes every file
  inside it, also those trashed before the folder was (`explicitlyTrashed` cleared), so a restore brings back every
  song deleted and every version superseded in the trash's 30 days; and a folder's trash reaches its children over tens
  of seconds (3,000 files), during which they still read as live. The superseded ones go back to the trash (D4's
  step 4, the owner's ruling 2026-12-08).
- Not supported, and said in the support page: sharing the folder with another person, moving it to a shared drive,
  adding files to it by hand (O2).

### D4. Files: the `SyncFolder` contract

**Done** (2026-12-07): `DriveFolderView`, `DriveListing`, `DriveOverlay`, `DriveUploads`, `DriveDownloads`,
`DriveDeletions`, `DriveRequests`, `GoogleDriveErrors`. Built otherwise than first written, the text below following
the code:

- a `trashed = false` listing's entries that say `trashed` are dropped, every file of a name listed more than once is
  confirmed by id, and a repair trashes a file in favour of another only while that other is live when asked (S6: a
  listing still shows a trashed file for seconds);
- the listing's own repairs are recorded as this process's writes, as uploads and deletions are;
- an upload expecting a version a device deleted still answers `Conflict` when another live file holds the name, and a
  new version keeps the spelling of the file it replaces;
- `stillHolds` answers a file only while the name it was asked under still leads to it (a conflict copy numbered aside
  is not held), and holds one that is live under a folder of its role this device never found;
- `restoreDeleted` writes the trashed bytes as a new file rather than untrashing (a device's index may still hold the
  old revision, which it would never download again).

One pure function does the thinking, and it is where the tests go: `DriveListing` takes everything the folders hold
(id, name, parent role, head, checksum, size, created, `replaces`, `supersededBy`) and answers the listing the engine
sees plus the repairs to make. The provider applies its answer to the listing **whether or not the repairs then
succeed**, so the engine never sees two files under one key; repairs are best effort and repeat next run.

**`list`**

1. The change cursor first (`changes.getStartPageToken`), so nothing between it and the listing is missed; what it
   repeats the watcher already tells from its own writes.
2. The folders (D3), then every folder's children, in parallel, each a single-parent paged query
   (`'<id>' in parents and trashed = false`, `pageSize=1000`, only the fields above). A page that fails, or one flagged
   `incompleteSearch`, fails the listing as `SyncNetworkException`. Never a partial answer.
3. **This device's own recent writes, laid over it** (in memory, ten minutes; S6 sets the time): a file this process
   created or renamed that the listing lacks or shows stale is added from its `files.get`; one it trashed is dropped.
   This is the read-your-writes `SyncFolder.list` promises ("never older than what this device last read or wrote"),
   which Drive's listing does not.
4. `DriveListing`'s rules, per folded name (`LibraryFiles.identityKey`) within a role:
   - **Superseded**: a live file another live file names in `replaces`, itself without `supersededBy` → not listed;
     repair: finish its trash. A live file with `supersededBy` came back from the trash (by hand, or with its folder):
     where its chain of `supersededBy` (trashed versions asked by id, five at most) reaches a live file, it is
     superseded too and trashed again in favour of the one standing at the chain's end; where it reaches nothing live,
     it is the user's restore, a duplicate below (the owner's ruling, 2026-12-08). One marked `keptBeside` equal to
     its `supersededBy` was untrashed by an edit that met a writer outside Campfire, and stands.
   - **Same bytes** (equal checksum and size): the oldest is listed; repair: trash the rest. A retried create and two
     devices importing one song end here.
   - **Different bytes, a document collection**: the oldest keeps the name; each other is listed under the next
     numbered name free among the folded names of the role, numbered as the engine numbers a conflict copy (the same
     function, moved to where both can reach it if need be); repair: rename it so. Deterministic, so two devices
     repairing at once agree.
   - **Different bytes, a `CONTENT_FILE` collection** (named by content, never renamed): the oldest is listed; repair:
     trash the rest. The engine checks a picture's bytes against its name on every transfer and replaces a damaged one
     from an intact side.
   - **Folder documents and shared copies**: the oldest is listed; repair: trash the rest.
5. The listing carries the revisions of every document at the library folder's top, whatever its name
   (`documentRevisions`: `preferences.json`, `shared-links.json`, and `library-moved.json`, which is read only when
   listed; without them the engine downloads `preferences.json` every run), the shared copies apart (`sharedFiles`), and the hash: `sha256Checksum`, null where Drive gives none (it only
   costs a transfer). `contentHashOf` is the plain SHA-256 of `:data:model` (`SyncFolder`'s KDoc says so already). A hash of another format than the listing's would re-upload every picture and shared copy every run:
   one test pins the two together.
6. The name → id map of this listing is kept for the calls below; a name it lacks is looked up by listing its folder.
   **No request ever puts a name into a `q`** (apostrophes and backslashes would need escaping); names are matched
   here.

**`upload(kind, name, bytes, expectedRevision)`**

- Ids come from `files.generateIds` (a batch kept in memory), so a create resent after a timeout answers 409, read as
  "created": no retry makes a second file. Up to 5 MB `multipart`, above it `resumable` (attachments reach 50 MiB).
- **Expecting none**: a live file under the folded name (the map, confirmed by `files.get`) is a `Conflict`. Otherwise
  create. Two devices creating at once is a duplicate, `list`'s to resolve.
- **Expecting `<id>:<head>`**:
  1. `files.get` of that id. Gone, or trashed without `supersededBy` (deleted by a device): create, replacing nothing,
     as Dropbox writes an update over a deleted file. Trashed with `supersededBy`, another head, or another name than
     asked (renamed as a duplicate): `Conflict`.
  2. Create the new file, `replaces = <id>`.
  3. Trash the old one and mark it `supersededBy`, asking for its head in the answer. A head that is no longer the
     expected one means a writer outside Campfire changed it in between: untrash it at once (the mark stays, so `list`
     reads it as a duplicate and keeps both). Whatever step 3 does, the answer is `Written`: the new file exists, and
     `list` finishes or resolves the rest.
- `SyncNetworkException` wherever the outcome is unknown, any other exception only where nothing was written, as the
  contract's KDoc requires (`ConflictResolver` takes back its copy on that word).
- `storageQuotaExceeded` is `SyncRemoteStorageFullException`, from uploads only.

**`download(kind, name, maxSize)`**: the id from the map; `files.get` for size, head, and checksum; over `maxSize`
is that file's failure before any body is asked; then `alt=media`, read no further than the declared size
(`network/BoundedDownload`'s rules), and checked against size and checksum: a mismatch (changed in between) is read
once more, then that file's failure. A file found trashed and `supersededBy` is followed to its replacement (five
steps at most). The revision answered is the one fetched.

**`delete(deletions)`**: per file, one call: trash by the id in the expected revision, asking for the head in the
answer. Gone or already trashed is deleted. A head that moved: untrash, and count it deleted, as the contract says
(left where it is, the next run sees it changed). A few at once, as fast as S9 shows Drive takes them; Drive's batch
endpoint is an option only if that is too slow for the stretch other devices see a folder half deleted.

**`stillHolds(files)`** (E1): `files.get` by the id in each revision; held when live and under a folder of its role,
**or trashed and `supersededBy` a file that is** (an edit whose new file the listing does not show yet: the song is
there, in its next version, and must not be deleted here meanwhile).
Dropbox's `hasSharedFile` reasoning applies: **`hasSharedFile` is overridden** too, by a listing of `shared/` alone
plus the copy's `files.get`, never the default (a copy missing from a listing would mark its share dead for good).

**`restoreDeleted(kind, name)`**: the role's trashed children (single-parent, `trashed = true`), matched by folded
name here; the newest one a device deleted (no `supersededBy`), else the newest, is written again as a new file under
its own spelling. Any refusal is "not restored".

**Folder documents** (`downloadDocument` / `uploadDocument`): versions are files here too, and since a duplicate
cannot be numbered, the upload ends by **looking again**: after the create and the trash it lists the library's
documents, and if a live file of that name older than its own is there (another device wrote at the same moment), its
own is trashed (by the listing's repair) and it answers `Conflict`, which is what the registry's and the preferences'
retry loops are written for. A look that fails is `SyncNetworkException`: the write landed, its standing unknown. A
read follows `supersededBy` from the id the last listing gave, and lists the documents again before answering "none".
Where the listing lags and both stand, the next read keeps the oldest: the loser's edit is lost (see Accepted edges).
A document over the cap throws `SyncDocumentTooLargeException` with its revision before the body.

**Errors** (`SyncHttpTransport` with a Drive `SyncHttpErrorMapper`, and a Drive `ensureSuccessful` like the top-level
one in `dropbox/DropboxTransport.kt`): 403 `userRateLimitExceeded` and `rateLimitExceeded`, 429, and 5xx slow down and
retry (a first sync **will** be limited and must not fail for it); 401 renews once, then is a refusal; 403
`domainPolicy` is a refusal (`SyncAuthorizationException`); `insufficientFilePermissions`, `appNotAuthorizedToFile`,
and an abuse flag fail that file; an undecodable answer is the network. `SyncScopeMissingException` is never thrown:
one scope covers sync and links. Per-call bounds in the browser as `DropboxTransport`'s companion sets them.

### D5. Watching for changes

**Done** (2026-12-07): `DriveChangeFeed`. A trashed library folder is reported as a document change, so a run follows.

- `awaitChanges(cursor)`: `changes.list` from the token every 30 s for four minutes, cancellable between polls;
  `true` at the first change that is not a shared copy's, `false` at the end. A poll that cannot reach the service is
  `SyncNetworkException` (the watcher's backoff is built on when it comes). Two list calls a minute in front are 200
  units of 325,000.
- `changesSince(cursor)`: `changes(fileId, removed, file(name, parents, trashed, headRevisionId, sha256Checksum, size,
  appProperties))`, mapped by parent role: a live file as a file with its `<id>:<head>` revision (without the head
  every own write looks foreign and costs a run), a trashed one as a deletion, a library document by its name, and
  **nothing under `shared/`, ever**.
  - **An edit is a new file and a trash of the old under one name: report the file and drop the deletion**, or every
    own edit reads as another device's deletion and starts a run on every device in front.
  - `removed` (no file in the answer) is that file's deletion only while the name it was last listed under still
    leads to that id (the user deleted a song for good in Drive); every other one is ignored. Campfire only ever
    trashes a library file, and a trash is a change of its own first; what Drive removes routinely is its 30-day-old
    trash, where every edit leaves a version (O4), and other devices' stopped copies, and neither may start a run.
- A change to `shared-links.json` alone is reported as a document, so `SyncRemoteWatcher` refreshes the mirror without
  a run, as with Dropbox.

### D6. Shared links

**Done** (2026-12-07): `DriveSharing` (the copy, the link, stopping, `NotPublic`); the download address with P3
(2026-12-08); links made, the two libraries' lists merged, a copy found and stopped in either library's `shared/`, and a
copy listed without a checksum kept by its revision (2026-12-08, "Open questions, 2026-12-08" 1 and 2). Left: the import's answer to a copy flagged as abusive, measured in Phase 4 (an anonymous download that
is refused reads as `Missing`, as a deleted copy's does).

- **The copy**: `shared/<shareId>.zip`, created like a library file (generated id), then **updated in place** by
  `files.update` after a `files.get` shows the expected head (else `Conflict`, which the engine drops). A copy that is
  gone answers `Conflict`, never a new file: a new id would be served by no link.
- **The link**: `permissions.create(type=anyone, role=reader)` on the copy; `SharedLinkResult.Created(GOOGLE_DRIVE,
  [fileId])`. Called once per share by the engine; a repeat answers the same permission (S4).
- **Stopping**: `files.delete` (permanent, so the link dies at once, S4); 404 is success.
- **Download address**, built in `:data:model` from the validated id, never taken from a link:
  `https://www.googleapis.com/drive/v3/files/<fileId>?alt=media&key=<the Links project's key>`. The
  `drive.usercontent.google.com` and `drive.google.com/uc` addresses have no CORS or show an interstitial; never those.
- **Refusals**: a Workspace domain that forbids public links (400 `invalidSharingRequest`) is `NotPublic`; a copy
  flagged as abusive cannot be downloaded anonymously, and the import reports it gone, as a deleted one.
- `deleteStoppedCopies` rests on Dropbox writing an update over a deleted copy as a new file (`SharedCopyDeletion.kt`,
  "measured on Dropbox"). On Drive that upload is a `Conflict` and writes nothing, so the second deletion finds
  nothing: harmless; say so in that KDoc and in `shared/CLAUDE.md`.

### D7. Tests

**Done** (2026-12-07): items 1–4 and 6, and item 5's feed and error mapper (401 renewal, 429, and 5xx among them);
(2026-12-08) item 5's token sources and D2's list (`GoogleDriveSignInTest`, `GoogleDriveNativeSignInTest`,
`SyncConnectionManagerNativeTest`, `CampfireGoogleDriveConfigurationTest`, `DesktopSyncAuthenticatorTest`).
The Drive run of the simulation has Drive's measured faults as its norm (three listings in four still showing files
trashed seconds ago, in either reading of S6; a folder search missing a new folder; a lost answer resent inside the
call; trash purges; the overlay's window expiring), and judges a settled folder from `FakeDrive`'s own files: one live
file per name, no live file outside the folders, nothing in a duplicate folder, and **no version only in the trash**
(every trashed file was deleted by a device or leads through `supersededBy` to a live one, without a cycle). 10,000
seeds by hand pass, and on 2026-12-08 seeds 301 to 50,000 ran by hand, three failing (see "Open questions,
2026-12-08"). With Drive links made (open questions 1 and 2 built), seeds 1 to 50,000 ran by hand on 2026-12-08 with
shares reaching Drive, and every one passed, the checks that a registry entry names its one public copy by id among
them.

The order of worth, highest first. A test is behaviour, not a mirror of the code.

1. **`FakeDrive`**: an in-memory Drive behind Ktor's `MockEngine`, in the remote module's tests: files with ids,
   parents, names that repeat, heads, checksums, trash, `appProperties`, generated ids with the 409, the change feed,
   permissions, the errors above, and **knobs for what Drive may do**: a listing that lags by N writes or drops a
   file, a search that misses a new folder, a request that lands but times out, a pause between any two requests of one
   call for another device's write. Answers shaped from S7's real ones.
2. **The engine's own tests over the real provider on `FakeDrive`**: `TwoDeviceSyncTest`'s cases and `SyncSimulation`
   (devices, kills, offline, listing faults) driving `GoogleDriveSyncProvider` instead of `FakeSyncProvider`, the
   simulation's promises unchanged: no saved version lost, every device converging, a shared link following renames
   and stopping only on a stop. This is the test that decides whether Drive ships. Both suites take their cloud as a
   parameter after this, on every platform. The bridge is the future library's boundary, never a reach into internals
   (`sync-library-extraction.md`): `FakeDrive` lives in `:data:source:remote:testing` (a module of its own, depending on
   nothing of Campfire's beyond what extraction moves into `libs:sync:api`), and the provider is built through its one
   public factory, `googleDriveSyncProvider`, which the app's wiring uses too; the sync module's tests depend on the
   remote implementation, as `:data:source:local:implementation`'s already do. Run the simulation by hand with far
   more seeds before Phase 4.
3. **`DriveListing`**, exhaustively (pure): every rule of D4's step 4, chains of `replaces`, a restored file, three
   concurrent versions, duplicates differing only by case or Unicode form, a numbered name already taken, two devices'
   repairs agreeing.
4. **Each call against `FakeDrive` with a write injected between its requests**: upload (every branch of step 1, the
   untrash of step 3, a create resent), delete (the head moved), documents (the losing writer answers `Conflict` and
   leaves one file), download (changed in between; superseded in between), `restoreDeleted`, `stillHolds`,
   `hasSharedFile`, the folder merge (a child added to the duplicate after the merge is still listed).
5. The change feed's mapping, the error mapper, the token sources, and D2's list.
6. A guard against quadratic work in `DriveListing` over a 3,000-file listing (`assertTakesTimeInProportion`).

### D8. Docs, in the same changes

**Done:** the Drive package's own `CLAUDE.md` (the module's points to it), `remote/api/CLAUDE.md`'s `stillHolds`,
redirects, and native authorization, `sync/run/CLAUDE.md`'s known limit, `shared/CLAUDE.md`'s note on a deleted copy,
and (2026-12-08) sign-in per platform, the token sources, and which builds offer Drive (the module's, the package's,
`connection/`, `app/android/`, `.github/`).

`data/source/remote/implementation/CLAUDE.md` (a Google Drive section: versions are files, the folders, the overlay,
the feed, links, sign-in per platform, never revoke; the provider-core section's redirects), `remote/api/CLAUDE.md`
(`stillHolds`, redirects per provider, the native authorization), `sync/run/CLAUDE.md` (the known limit), and
`shared/CLAUDE.md`. Only what the code cannot say.

## Phase 3: the product

### P1. Capabilities

Nothing to add if every gate passes: both providers do everything, and the UI needs only the provider's display name
("Dropbox", "Google Drive": product names, not translated). No capability flags are built for cases the bar forbids.

### P2. Picker, switching, and strings

**Built** (2026-12-08). What the code cannot say:

- **Connect per service** (`providersToConnect`, `ui/sync/SyncProviderChoice.kt`): one per service the build offers, in
  its order (Dropbox, Google Drive), named in full with the app's own cloud icon (no logo): Settings' rows
  (`ActionListItem`), the onboarding's and the Link preview's buttons (`ConnectSyncProviderButton`). With one service
  every place looks as it did. A failed connection offers only its own service, everywhere.
- **The export's Link tab with two services** has no floating Connect: a button each in the preview, under the message
  naming both (`share_not_connected_any`), since a single button in the corner would make one of them the way.
  *Decided by the executing agent, for the owner to check.*
- **Disconnect from a failed connection** is a Settings row, shown only where the build has two services (a build with
  one looks as it did): it forgets the failed service's credentials so the other can be picked. *Decided by the
  executing agent, for the owner to check.*
- **Stop sharing everything first** is a checkbox in the Disconnect confirmation while anything is shared; ticked, both
  Disconnect and Move wait for every share to stop, and a failed stop leaves the account connected, its snackbar saying
  why. *Decided by the executing agent (a checkbox rather than a fourth button), for the owner to check.*
- **O6 is built** (`connection/CLAUDE.md`, "Arriving from a move"): every disconnect writes `sync-arriving-from-move`,
  the next connection's first completed run takes the note it finds as dismissed and crosses the mark off.
- **Strings**: each of the 16 keys naming Dropbox has a `_google_drive` twin, chosen by `providerString`; the two
  sentences shown before a choice (`onboarding_sync_message`, `share_not_connected`) also have an `_any` form naming
  both, used only where the build offers both. New: the connected row's and the Disconnect confirmation's twins (the
  service named in every build) and `settings_sync_disconnect_stop_sharing`. No Connect has a description: O2's caveat
  lives only on the support page (the owner's call, 2026-12-08). Polish, Czech, Slovak, and Ukrainian name the service
  as Google's own UI does (Dysk Google, Disk Google, Google Диск), inflected. A share's messages name the provider of its link (P3's
  `SharedLink.Readable.provider`).
- **UI tests**: `SyncProviderPickerTest` (two services, one, a failed connection, a connected Drive account), the onboarding's and the Link tab's
  two-service tests, and `SharedLinksTest` (both Connect rows; the confirmation's choice and Move).
  `disconnectedSyncDefinitionsOffering` and `connectedSyncFakesOffering` list both.

### P3. Share links v2

v1 is `1.<kind>.<shareId>.<fileId>.<rlkey>.<title>` (`ShareLinks.kt`), and `SharedLink.downloadUrl` in `:data:model`
is Dropbox's address alone.

- **Dropbox keeps writing v1**, so every released app keeps opening Dropbox links. Drive writes
  `2.gdrive.<kind>.<shareId>.<fileId>.<title>`, the file id by `[A-Za-z0-9_-]{20,64}`. Released apps read it as
  `FromNewerVersion` in every address form and say "update Campfire", the right message (checked against today's
  grammar); a bare v2 payload pasted into one is silently no link, and links are never shared bare.
- `SharedLink.Readable` gains the provider, and `downloadUrl` is built per provider from validated parts.
  `ShareLinks.create` and its caller in `SharedLinksMappers.kt` take the provider's parts; `storedParts()` in
  `SharedLinksRepositoryImpl.kt` accepts Drive's one part beside Dropbox's two. (`dropbox/DropboxSharedLinkAddress.kt`
  parses Dropbox's answer and has no Drive sibling: Drive's answer is the id.)
- `shared-links.json` entries (`SharedLinksEntry`) gain defaulted `provider` and `parts`, in
  `SharedLinksFormat.ENTRY_KEYS`; Dropbox entries keep `fileId` / `rlkey`, so older builds on a Dropbox account read
  them as before. A registry lives in one service's folder, so it never mixes providers; an older build on a Drive
  account cannot exist. A stored-format change: fixture and test.
- **What remembers an import by the link's file id** becomes provider-qualified for Drive (`gdrive:<id>`), Dropbox's
  staying bare so remembered imports still match: `ImportRequest.sharedLinkFileId`, `SharedLinkPart.fileId`,
  `UserPreferences.sharedLinkImports` (stored), and `Get`/`RememberSharedLinkImportUseCaseImpl`.
- **Opening a Drive link needs no Google account and no connection**, on every platform, whatever the user's own
  provider. The import's download has no host list and a 60 s stall limit, so nothing else changes there; on the web it
  is a CORS `fetch` (S4).
- **The website's `/s/` page** (`../CampfireWebsite/s/index.html`) hand-copies the grammar and only links to the
  download (it fetches nothing): the v2 pattern and Drive's address, in the same release, or a Drive link there says
  "newer version" for ever.
- Tests: `ShareLinksTest` (v1 unchanged, v2, crafted parts refused), `SharedLinksFormatTest`, the upgrade fixture,
  `RememberSharedLinkImportUseCaseImplTest`.

**Built** (2026-12-08), but for making Drive links:
- `ShareLinks` reads and writes version 2 beside version 1; `SharedLink.Readable` names its service and its `parts`,
  `downloadUrl(googleDriveApiKey)` builds each service's address, and `importKey` is the import's memory key (`gdrive:`
  for Drive). A version 2 payload naming an unknown service is `FromNewerVersion`, a malformed `2.gdrive.` one no link.
- The key reaches the import only through the remote layer: `ImportDownloadRemoteSource.sharedLinkDownloadUrl` (the
  generated `GOOGLE_DRIVE_KEYS.apiKey`, the web's from `webApiKey`), `ImportDownloadRepository.downloadSharedLink`, and
  `DownloadSharedLinkUseCase`. A build without a key gets a 403 for a Drive link, which reads as a link gone.
- `SharedLinksEntry.provider` and `parts`, absent for Dropbox, so a Dropbox entry is written as before
  (`upgrade-5.8.2/preferences/shared-links.json`, written by 5.8.2's own mirror, and `SharedLinksUpgradeFrom582Test`).
- The import's memory keeps its stored keys (opaque strings); only the code's names say "key" now (`sharedLinkKey`,
  `linkKey`).
- `SyncFolder.hasSharedFile(shareId, linkParts)`: Drive asks the id the registry's entry stores too, which closes the
  Review's "Left" item on a fresh process.
- **Making a Drive link** (2026-12-08, c47f46adb), once "Open questions, 2026-12-08" 1 and 2 were decided and built: a
  Drive share is listed under its service with its file id.
- **The website** (`../CampfireWebsite`, branch `drive-links`, one commit, not pushed): the v2 pattern beside v1, a
  Drive link opened in the app or the web app, and Drive's direct download built from `googleDriveKey`, which is left
  empty, so no direct download is offered for a Drive link until the owner sets a key restricted to the site's
  address. The app's key was not copied there, since it is unrestricted and `local.properties` holds no `webApiKey`.

### P4. Release

- **Done** (2026-12-08): no switch; every publish workflow's `require_secrets.py` call names its platform's Drive
  secrets (`publish-all.yml` all of them; `GOOGLE_DRIVE_WEB_API_KEY` stays optional), so no store build ships half
  configured.
- The Mac App Store build already holds `com.apple.security.network.server` (`app/desktop/app-store.entitlements`); an
  any-port loopback needs nothing more. Its justification text and the comment beside it name the Dropbox redirect:
  reword both.

### P5. Docs and listings, in the release that turns it on

- Root `CLAUDE.md`: the privacy list (`www.googleapis.com`, `oauth2.googleapis.com`, `accounts.google.com`; Android's
  token from Play services; link downloads from `www.googleapis.com` beside `dl.dropboxusercontent.com`) and a product
  rule (one provider at a time; the Drive folder is Campfire's own).
- `app/android/CLAUDE.md`, `app/ios/CLAUDE.md`, `app/web/CLAUDE.md`, `.github/CLAUDE.md` where they name Dropbox's
  redirects and secrets; `SharedLink.kt`'s KDoc; the CORS remark in `HttpClientFactory.wasmJs.kt`.
- The store listings in every language (`documentation/store-listings`: descriptions, `screenshot-texts`, the App
  Store review notes, the Mac entitlement texts), the README, and the website (index, support, privacy, `llms.txt`, in
  every language): what Drive is given (one scope, only Campfire's own files), O2's line, and how to end the
  connection everywhere.
- `OpenSourceComponents.kt`, the licenses, and `THIRD_PARTY_SOFTWARE.md` for `play-services-auth` and what it brings.

## Phase 4: live verification, then the release

Done by the executing agent, not left as a list for the owner. Against the test accounts only (the
app can touch only its own folder); the consent clicks are the owner's.

- **The live recipe of the Dropbox tests, on Drive**: two desktop homes and the REST API as a third device. Run the
  cases the design exists for and read the folder afterwards through the API: both devices creating one name at once;
  both editing one song at once; an edit against a deletion, both orders; a process killed between an upload's create
  and its trash; a share made on two devices at once; 300 songs deleted on one while the other syncs; a first upload of
  3,000 songs (time it against Dropbox's); the library folder renamed, then trashed, then restored in Drive; and the
  five measurements the review left ("Review, 2026-12-07").
- **Sign-in on each platform once**: Android emulator (debug app, then with a second Google account on the device:
  Connect asks `authorize()` with no account pinned, so check which account a silent answer names and that the consent
  lets the user pick; and the activity rotated during the consent),
  iOS simulator, desktop, and the web on `localhost:8080`, each ending in a completed run; then a token left to expire
  (an hour) and a run after it; then the grant removed in the Google account and the app's answer.
- **A Drive link opened** on each platform by a device connected to Dropbox and by one connected to nothing, and from
  the website's page.
- The release: `prepare-release` as ever. The provider ships dark in any release before it (no keys, so no button), so
  Phases 1 and 2 can land on `main` as they are done.
- After the release the owner watches two pages for a week: the Links project's quota and the main project's error
  rate. Nothing in the app reports either.

## Review, 2026-12-07

Five independent reads of the provider (the contract, `FakeDrive` against Drive's documentation and the spikes,
concurrency and folders, the tests, this plan against the code), each finding reproduced by a failing test before its
fix. Fixed, and now in the text above: a version trashed moments ago read as live from a lagging listing (the fresh
edit numbered aside, or a folder document's newest version trashed, up to a cycle of trashed versions with none
standing); the duplicate folders' day measured by the device's clock, and a duplicate trashed in the pass that emptied
it; runs started on every device by Drive's trash purge and by a stopped copy; a document read from a stale id as
"none"; a connection stored before its account was known; uploads over 5 MB naming no revision; `stillHolds` asking
about a whole library at once; and smaller contract breaches (spelling, a copy's `Conflict`, validation before any
request).

**Decided by the owner** (2026-12-07): the second option, built before Phase 4. A library the user trashes in Drive and restores weeks later merges as the *older* duplicate, and
the oldest file keeps a name: every song edited since the trash comes back in its old version beside the current one
(numbered, nothing lost), but `preferences.json` and `shared-links.json` cannot be numbered, so the restored, older ones win and
the current ones go to the trash (`supersededBy`, restorable): preferences roll back and shares made since leave the
list, their links working on. The options were to keep that (rare, and what the user restored) or to let the folder
document of the library this device was writing into win over one from another library folder; the owner chose the
second, so the current preferences and shares stand and the restored ones go to the trash. Songs are unchanged: both
versions stay, numbered. **Built** (2026-12-08) in `DriveListing`, not in the folders' moves: while the library has
several folders, a folder document made since the newest library folder was made comes before an older one. "The
library this device was writing into" is read as that, the newest library, so that every device (a new one with no
stored folder ids too) decides alike, and the rule rests on creation times, which the merge's moves of the documents
into the oldest library leave as they were. Tested in `DriveListingTest` and on `FakeDrive`
(`GoogleDriveFoldersTest`: trash, edit on, restore, and a run). Its edge: two devices connecting to an empty Drive at
once, one writing a document before the other's library exists, now keep the later document instead of the earlier;
the preferences' merge answers that race, and the registry's by share id since "Open questions, 2026-12-08" 1, which
also merges a restored library's shares back beside the current ones rather than trashing them.

**Measured 2026-12-08, and decided by the owner the same day:** a restore brings back more than the songs edited since
the trash. Drive's untrash of a folder untrashes every file in it, those trashed before it too, so every version
superseded in the trash's 30 days came back, each taking its name from the current version (numbered), shared copies
rebuilt from the old versions, and an older `preferences.json` able to win. Now a live version carrying `supersededBy`
whose chain reaches a live file goes back to the trash (D4's step 4; `GoogleDriveFoldersTest`, `DriveListingTest`),
the versions an edit untrashed beside a writer outside Campfire excepted by their `keptBeside` mark. Every song deleted
in those 30 days comes back with the folder too, and that is accepted (the owner, 2026-12-08): Drive cannot tell a
folder's restore from the user restoring those files one by one.

**Not answerable on `FakeDrive`; measure in Phase 4** (the code is defensive both ways, the fake offers both).
**Measured 2026-12-08** on the test account:

- what a listing's stale entry says after a trash: today's metadata (`trashed: true`) or the old (S6 counted only that
  it was listed). **Still open**: not reproduced in 177 trials with one client;
- a resumable upload's last answer: **it carries the `fields` asked for, and the browser may read the session's
  `Location` header**;
- a purged trash: **it reaches a `drive.file` app's change feed as `removed`** (ignored either way);
- a 0-byte file: **it has a `headRevisionId` and checksums**, so it is listed and not uploaded again;
- whether ids generated for one account are refused by another (they are dropped on every account change regardless).
  **Not measurable** with one test account.

**Left, where it belongs:**

- ~~D2: `about.get` at sign-in asked once; the folder view, overlay, and names not cleared on another account.~~ Both
  done with D2 (2026-12-08).
- ~~P3: `hasSharedFile` knows a copy's id only from this process's listings and writes~~: done with P3 (2026-12-08),
  the entry's id is asked too.
- The engine, not Drive's: a picture or attachment listed without a hash cannot be found damaged
  (`ImageTransfers.settleWithCopyHere` reads no hash as intact), so a damaged folder copy is never replaced. Drive gave
  every file a checksum (S7), so the simulation leaves that fault off pictures
  (`DriveMeasuredFaults.CHECKSUMS_MISSED_ON_CONTENT_FILES`); an engine rule to change only with the owner.
- A collection file's `download` follows `supersededBy` five steps and then fails that file for the run, without
  listing again as documents do; the next run's listing has the new id.

## Open questions, 2026-12-08

Found by the simulation by hand; each needs an engine or registry rule, so nothing was changed (the brief's rule).

1. **Two libraries' lists of shares.** While a Drive holds two library folders (a folder search missing a new one, S6),
   each device can write `shared-links.json` into its own; the listing kept one, and the other's shares left the list
   while their public copies stayed. **Decided and built** (the owner, 2026-12-08; 63ae74896): the lists are merged by
   share id. Every entry of either stays; for an id in both, the entry of the version the listing keeps (a library made
   later first, as for every folder document) stands, `copyMissing` sticking. Every share an edit takes out is noted in
   the list's `stopped` (the newest 1,000), so a merge never brings a stopped share back. The provider does it
   (`FolderDocumentMerges`, the engine's merge handed in when it is built; `DriveDocumentMerger`): a full listing writes
   the merge as a new version of the kept one, marked `merged=<ids>` so the next listing keeps it, and trashes the
   others only once it reads the kept one holding all of them. Two versions written from one (a race, not two lists)
   are not merged: the later writer withdraws its own on its look again. A share withdrawn so (two devices sharing one
   item at once) is noted in `stopped` (the owner, 2026-12-08): measured live, its withdrawn version came back with a
   restored folder and was merged, the share's id back as an orphaned entry (`SharedLinksRepositoryImplTest`). Then the copies: the merged list names copies
   in either library's `shared/`, so a copy is found by its link's id in any live shared folder, and a stop deletes it
   in any shared folder a mark search finds (6a92ae7fd). Tests: `GoogleDriveFoldersTest` (two libraries, a restored
   library), `SharedLinksDriveMergeTest`, `SharedLinksMergeTest`, and the simulation.
2. **A shared copy Drive lists without a checksum** was built and uploaded again on every run. **Decided and built**
   (the owner, 2026-12-08; 1a86d44ca): `built.revision` records the revision the build uploaded or found, and a copy
   listed without a hash counts as current while it is at that revision; at another one it is built, and uploaded,
   once. Recorded in the list rather than on the device, so any device's build counts; a version that drops the member
   costs one more build. Test: `SharedCopySyncTest`.
3. **Diagnosed (2026-12-08), three causes, one of them in the released engine; all three fixed.** Each seed traced
   with the engine's index and Drive's files after every run. The owner approved both engine rules (2026-12-08).
   - **32307: the engine's, and Dropbox's users have it (5.8.2).** B held `gig` (v1) in step, renamed it to
     `rehearsal`, and ran while the folder held `rehearsal` = v1 (A's same rename) and a new `Gig` = v5 (A's other
     file, folding to `gig`). Edit beats deletion made it download `Gig`; the disk write failed, so the index kept
     `Gig` = v1. B then renamed `rehearsal` back to `Gig`: its local `Gig` matched that stale entry, read as unchanged,
     and the plan downloaded v5 over it while deleting `rehearsal` (v1) from the folder as the rename's other half.
     A's next run followed the deletion. v1 was only in the trash: a real loss, not a strict check. No Drive fault is
     involved, and case folding isn't needed either. The same five steps with plain names (S, R) lose v1 on the
     Dropbox-like `FakeSyncProvider` with this engine and with 5.8.2's (scenario run by hand, not committed). The
     ingredients are one failed download and a rename back, so it is rare. The Dropbox simulation, seeds 1,001 to
     100,000 run by hand, never hit it. **Rule:** the mirror image of the planner's "a pass never deletes one version on
     both sides". A remote deletion of bytes that the same plan overwrites locally (a download over a local file the
     index calls unchanged, holding those bytes under another name) brings the deleted file back down instead. That is
     pure `SyncPlanner`, with no request, and B ends with `Gig` = v5 and `rehearsal` = v1, as A has them. **Fixed**
     (135f7c075), except where the listing shows the folder keeping those bytes under a name the plan leaves (a conflict
     copy another device made), whose deletion was asked for; the plain-names scenario is a `TwoDeviceSyncTest`.
   - **24062: Drive's listing goes back in time.** C renamed `HALLELUJAH` to `Café`, trashing `HALLELUJAH`. A
     downloaded `Café`, renamed it to `HALLELUJAH`, and synced about 20 s after C's trash. Its earlier listings had
     already left the trashed file out, but this one showed it again (the 30 s lag, one listing in sixteen), with the
     same bytes. The planner read the two as a first meeting in step, uploaded nothing, and deleted `Café` from the
     folder. A's next run, the trash now confirmed by `stillHolds`, deleted A's only copy. So v1 was only in the trash:
     a real loss. `run/CLAUDE.md` already puts such a listing outside `SyncFolder.list`'s contract ("never older than
     what this device last read"). Drive's overlay keeps that promise only for the device's own writes. The Dropbox
     simulation's stale listings never go behind the device's last run, and Dropbox's listings were current when
     measured, so Dropbox users are not exposed. **Rule:** a first-meeting twin (no index entry, same bytes on both
     sides) whose bytes the same plan deletes remotely under another name is asked of `stillHolds` before it is
     recorded, and uploaded if the folder no longer holds it. That is one request per such rename on Drive, and
     nothing on Dropbox, which answers no absences. The provider-side alternative would make Drive's listings
     monotonic: check by id a listed file that the process's previous listing left out although it was older. That
     covers no restarted process, though. **Fixed** by the rule (4ebd74296): `SyncOperation.Resolve.isTwinOfDeletion`,
     asked only of a provider whose `SyncFolder.confirmsAbsences` (Drive), and uploaded over the revision listed.
   - **31350 (never settles): the Drive provider's deletion, not the engine.** A writer outside Campfire overwrote
     attachment `339cb…` (file 201). C replaced the damaged copy (new file 006, and 201 trashed with
     `supersededBy` = 006). Then A, having pruned the attachment, ran on a stale listing (the simulation's own fault,
     within the contract) and deleted 201 by the revision its index knew. `DriveDeletions.deleteOne` trashes and then
     compares heads. The head had moved (the outside write), so it took 201 back out of the trash, although C had
     trashed it already. A live 201 carrying `supersededBy` reads as restored by the user. As the oldest it keeps the
     name, so every run after that, C uploads an intact copy, the next listing trashes it in favour of the damaged 201,
     and A and B fail the file for good. Nothing saved is lost. **Fixed** (f6f512872, Drive only): a deletion asks the
     file by id first, and one trashed already counts as deleted and stays in the trash; the trash's own answer could not
     tell, since a version an outside writer changed during an edit stands live with the same mark. An untrash whose
     answer shows a mark that was not there before (another device replaced it in between) trashes it again. Seed 31350
     settles. The extra request shifts the simulation's request-numbered faults, so seeds 1 to 35,000 now draw other
     scenarios: 24062 and 32307 no longer fail, and 13092, 16777, and 31600 lose a saved version, each failing the same
     way with the old deletion and a dummy request in its place, so not this fix's.
   - **13092, 16777, and 31600 (traced 2026-12-08): all three are 24062's.** In each, device X renames a song or
     setlist back onto the name another device had just renamed it away from, so the name has no index entry on X. X's
     next listing re-shows that trashed file (4, 16, and 24 s after its trash; X's previous listing in the same process
     had already left it out), with the same bytes; the planner records a twin in step, uploads nothing, and trashes the
     rename's old name. X's next run confirms the trash by `stillHolds` and deletes the only copy (13092: A's
     `song_1 (2)` = v6; 16777: A's `CAFÉ` = v10; 31600: B's `gig` = v5, after a purge). 31600's failed write only made B
     forget `gig`'s entry; it is not 32307's sequence. Not a provider bug, and Dropbox users are not exposed (as for
     24062). 24062's rule covers all three; so would the provider-side alternative, since none had a restarted process.
   - **After both fixes**, by hand: the Drive simulation over seeds 1 to 50,000 fails none (13092, 16777, and 31600
     included); the Dropbox-like one over seeds 1 to 100,000 fails only 31953, below.
   - **31953 (traced 2026-12-08): the Dropbox-like simulation's own fault, not the engine's.** The provider does not
     confirm absences in this seed. A saves `Hallelujah` = v3 naming picture `44f…`, which only A holds (B pruned its
     copy before syncing). A's next run lists partially; it uploads the song, but the picture's upload is refused. A's
     run after that lists partially again and leaves out `Hallelujah`, which the index knows. With no `stillHolds`
     answer, that reads as another device's deletion, so A deletes its copy (one file, within the guard). The pass
     deletes no picture, but A's pruning then drops `44f…`, since no song there names it any more. v3 stays live in the
     folder, but the picture it names was never uploaded, so it is on no device and not in the folder's history either.
     The same seed with absences confirmed takes the same steps and keeps `Hallelujah`. It needs a partial listing over a
     provider that confirms nothing. Dropbox's real provider pages `list_folder/continue` to the end and its listings
     were whole when measured. Drive asks every absence by id (`DriveDeletions.stillHolds`), independent of listings,
     and keeps everything on a refusal. So no real service is exposed. **Change (simulation only):** draw
     `ListingFault.Partial` only for a provider that confirms absences, as `FakeSyncProvider` already says a provider
     whose listings may be wrong must do. Keep stale listings, which never reach behind the device's last run. Built
     (2026-12-08): the Dropbox-like simulation over seeds 1 to 100,000 fails none, 31953 included. No check was changed
     and no seed was excluded.

## Order and working rules

1. Owner steps 1–5 (in parallel with Phase 1; nothing in Phase 1 needs Google).
2. Phase 1 (E1, E2), landed.
3. Phase 0's spikes as soon as the project exists; the table updated; gates and O1–O5 answered.
4. Phase 2 in the order D1, `FakeDrive` with `DriveListing`, D3, D4, D5, D7's engine suites green, D2, D6: all but D2
   done (2026-12-07), D6 ahead of it.
5. Phase 3 (P3 with the website), then Phase 4.

- One worktree, a commit per step that compiles, landed on `main` as the `commit-messages` skill says; the `code-style`
  skill before any source. The nearest `CLAUDE.md` before changing code in a package.
- **Stop and ask** where a gate fails, where a measured fact contradicts a row marked C or R that the design leans on,
  or where a step seems to need an engine rule changed beyond E1. Do not design around it alone.
- Delete this plan and its roadmap entry when Phase 4 is done.

## What can go wrong, and what answers it

| Failure | Answer | Proven by |
|---|---|---|
| Two devices write one song at once | Two files; `list` keeps both, one numbered | Simulation; D7.4 |
| A device edits while another deletes | The edit is another file and stands | `TwoDeviceSyncTest` on `FakeDrive` |
| Killed between create and trash | Next `list` finishes the trash (`replaces`) | D7.4 |
| A create resent after a timeout | Generated id answers 409 | D7.4 |
| Listing leaves a file out | E1: confirmed by id before any local deletion; no question asked | E1's tests; simulation with kills |
| Listing misses this device's own write | The overlay | D7.4 |
| Listing leaves out a whole collection, or the folder search misses | E1 holds every deletion; a duplicate library merges | D7.4 |
| Two devices connect to an empty Drive at once | Union of duplicate folders, merged; nothing trashed for a day | D7.4 |
| Two files differing only by case or Unicode form | Duplicates by folded name | D7.3 |
| Two devices write `shared-links.json` at once | The later writer looks again, withdraws, and retries | D7.4 |
| A share marked dead by a wrong listing | `hasSharedFile` asks the copy alone | D7.4 |
| A copy recreated under a new id, its link dead | Copies are only updated in place; gone is `Conflict` | D7.4 |
| Own edits waking every device | The feed reports the file and drops the paired deletion; revisions carry the head | D7.5 |
| Rate limits failing a first sync | 403 limits mapped to slow-downs | D7.5; S9; Phase 4 |
| Disconnect logging out the other devices | Never revoke | D2's test; S8 |
| Android token expiring mid-run or in the background | Renewed inside the provider from the `Context` | D7.5; Phase 4 |
| The user unticking the permission | One scope, and the answer's scope checked | D2's test |
| A link flood exhausting sync's quota | The key lives in its own project | S4 |
| Secret scanners reporting the public keys | Encoded in the generated source | D1 |
| A name with an apostrophe breaking a query | No name is ever in a `q` | By construction; a test with such a name |
| Provider A's index read against B | The index key names the provider | E2 |

## Accepted edges

Known, rare, and left: each is a moment's race on top of a listing that lagged, and none loses a saved song.

- Two devices writing a folder document within the same second **while the listing lags**: both stand until the next
  read keeps the older. A preference set on the losing device is merged again from its own values next run; a
  **share** registered by the losing device loses its entry, leaving a working link the app does not show, which Stop
  sharing everything removes.
- A song deleted on one device and imported again with the same bytes on another, within the listing's lag: the
  import can look in step with the deleted file and is deleted at the next run. Its bytes are in Drive's trash.
- A writer outside Campfire changing a file in place in the instant between an upload's check and its trash, and the
  app killed before the untrash: that outside edit is in the trash until restored by hand.
- Which of two concurrent versions keeps the name is Drive's creation order, not the engine's rule (this device's
  edit keeps the name). Both are kept either way.
- Drive's trash shows every replaced version for 30 days (O4); one restored by hand goes back to the trash while a
  version after it is live, and comes back as a numbered copy only where none is.
