<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read every fix of the review for regressions

Read each commit of `git log --reverse 9d6279c5e..ad1110283` that changes code, with every caller of what it changes, and try to break it. The
first-run change, the editor's pictures kept for an Undo, and the draft shelf were read already. Not read: Back on Android 12 and older; the
short menus; the search fields, shortcuts, and fonts on the web; smart punctuation on iOS (read only); direction marks in Hebrew, which must never reach
a file, an export, or a search; `XmpLocation`, which may change no other byte of a picture; self-defined chord names; the key written when a capo
changes; a song twice in a setlist on import; the sort titles; sheet titles that shrink; and the first round's own fixes of 2026-12-04.
