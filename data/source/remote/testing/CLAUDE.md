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
Google Drive behind Ktor's `MockEngine`, a client for it per device (`httpClient`), and connected credentials
(`FakeDriveCredentials`). The provider over it is built through `googleDriveSyncProvider`, never its internals.

- **Drive's own shapes**: answers and errors as Drive's (the spikes recorded them, `google-drive-sync.md` at
  `c95eeaf34`), so a test passing here fails the same way against the service. A request the fake does not know fails
  the test.
- **Knobs for what Drive may do**: `listingLag`, `trashListingLag` with `staleTrashShows`, `hiddenFromListings`,
  `missedBySearch`, `withoutChecksum`, `isListingIncomplete`, `landsThenTimesOut`, `answerInstead`, `elapsed`,
  `emptyTrash`, `spendGeneratedIds`, `refusedTokens` (a 401 for them), and `beforeRequest`, which runs another device's write between two requests of one call.
- `tokenRequests` holds the token endpoint's forms, decoded, so a test sees what an exchange or a renewal sent.
- Depends on nothing of Campfire's beyond what the sync library extraction moves into its api, so it moves whole
  (`libs:sync:testing`, `sync-library-extraction.md`).
