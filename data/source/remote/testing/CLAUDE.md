<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :data:source:remote:testing

Stand-ins for the services sync reaches, for the tests of any module (never main code): `FakeDrive`, an in-memory
Google Drive, and `FakeDropbox`, an in-memory Dropbox app folder, each behind Ktor's `MockEngine`, with a client per
device (`httpClient`) and connected credentials (`FakeDriveCredentials`, `FakeDropboxCredentials`). The providers over
them are built through `googleDriveSyncProvider` and `dropboxSyncProvider`, never their internals.

- **The service's own shapes**: answers and errors as recorded from the service, so a test passing here fails the same
  way against the service. A request a fake does not know fails the test. An answer that could only be taken from the
  documentation is named as such in the fake's KDoc: record it before relying on it.
- **Knobs for what Drive may do**: `listingLag`, `trashListingLag` with `staleTrashShows`, `hiddenFromListings`,
  `missedBySearch`, `withoutChecksum`, `isListingIncomplete`, `landsThenTimesOut`, `answerInstead`, `elapsed`,
  `emptyTrash`, `spendGeneratedIds`, `refusedTokens` (a 401 for them), and `beforeRequest`, which runs another
  device's write between two requests of one call.
- **Knobs for what Dropbox may do** are listed in `FakeDropbox`'s KDoc. Its listings are never stale or partial, since
  Dropbox's were never measured so: a test of such a listing uses `:data:sync:implementation`'s `FakeSyncProvider`.
- `FakeDrive.tokenRequests` holds the token endpoint's forms, decoded, so a test sees what an exchange or a renewal sent.
- Depends on nothing of Campfire's beyond what the sync library extraction moves into its api, so it moves whole
  (`libs:sync:testing`, `sync-library-extraction.md`).
