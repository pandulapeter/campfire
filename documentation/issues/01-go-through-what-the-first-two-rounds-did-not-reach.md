<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Go through what the first two rounds did not reach

Each item is tried with a test of the offscreen app (`tools/screenshots`) or a unit test, restarting on the same data where it says so.
The second round's report names these as not reached; everything else was.

- A song written, edited, renamed, and deleted, restarting after each step; pictures and attachments included.
- Every import source: a file of each kind, a zip, another app's backup, pasted text, a dropped file, and a second import of each.
- Every switch in Features turned off while its own screen, sheet, or sound is open, then on again.
- Performance mode and read only mode: every way to write, delete, or leave them.
- A shared link opened twice, and after another account was connected; the storage failing from the nth call on, tested inside its own module.
- The tab transposition fixes, the tag rows, the labels for screen readers, the Paste menu, and the clear buttons of the review's commits
  (`git log 9d6279c5e..ad1110283`), read with their callers.
- Back on Android 12 and older: `skippedByBackKey` must not go on refusing focus when a Back key's release never arrives.
- Chord names cut in the Chords tab's cells at 200% text in a wide window ("Csu…"): shrink them as the app does elsewhere.
