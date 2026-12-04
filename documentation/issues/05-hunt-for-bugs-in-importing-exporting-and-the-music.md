<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hunt for bugs in importing, exporting, and the music

**Kind:** hunt  ·  **Severity:** medium  ·  **Platforms:** all

Generate many songs (chords of every kind the parser reads, tabs, grids, `{define}`, sections, odd spacing, every notation) and check with throwaway
tests that: a song transposed up and down again, or written and read again, is the same; a chord's first character stays over its syllable; a song
exported as ChordPro, text, zip, and PDF and imported again keeps its words, chords, and setlists; every chord name shown has a diagram whose notes
are the chord's. Keep a test only for what it catches.
