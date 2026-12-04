<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hunt for bugs in sync and shared links

**Kind:** hunt  ·  **Severity:** high  ·  **Platforms:** all

The review never exercised sync. Read `data/sync/implementation` and the Dropbox source in `data/source/remote/implementation`, and drive
the engine with the fakes its tests have. What must never happen is a lost or silently reverted edit. Try, across two devices:

- a run cut off at each step (network lost, process ended, the app in the background), then run again;
- an edit during the run, on the same song on both sides, and a deletion against an edit;
- names differing only in case or in Unicode form, and songs, pictures, and attachments renamed together;
- a shared link whose song was renamed, deleted, or had its pictures removed; one opened twice; one whose folder is gone;
- the account disconnected and another connected; a full account; answers of 409, 429, and 5xx at each call.
