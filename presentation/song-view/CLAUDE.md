<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:song-view

A song drawn, on screen and on paper: the song view and its grid, pages, and strip (`ui/songView`), its layout
(`ui/songLayout`), staff notation (`ui/notation`), the PDF (`ui/print`), the ChordPro text field and its highlighting
(`ui/chordProField`), the Shortcuts rows over it (`ui/chordProToolbar`) and its find and replace (`ui/chordProSearch`), a chord chart's controls (`ui/chart`, the chord lane and its sheets), the song editor's Visual pane's song drawn and
edited in place (`ui/visual`), the workbench the Backing
screen, the song editor's Visual pane, and song details' groove sheet share (`ui/workbench`: the step grid, the tempo,
and the chart part), the groove picker and the pill every groove is changed by (`ui/groovePicker`), song details' backing controls and
the sheets of a song's grooves, which the song editor shares (`ui/songBacking`: the play and groove chips' backing, the
song's grooves, the groove sheet's host), and what
every screen shares (the `ui/screens` package itself, which draws the Preferences pill). The highest shared module:
every feature depends on it, and through it on the rest. Each package's rules are in its own `CLAUDE.md`.
