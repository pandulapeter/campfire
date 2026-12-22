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
(`ui/chordProField`), the quick button rows over it (`ui/chordProToolbar`, who the editor writes for being `ui/players`'
`WritingFor`, which the Visual pane shares) and its find and replace (`ui/chordProSearch`), a chord chart's controls (`ui/chart`, the
chord lane and its sheets), the song editor's Visual pane's song drawn and edited in place (`ui/visual`), the
workbench the Backing screen, the Visual pane, and a song's style sheet share (`ui/workbench`: the step grid, the
tempo, and the chart part), the style picker and the pill every style is changed by (`ui/stylePicker`), a song's
backing played from its page and the sheets its styles are picked and edited in (`ui/songBacking`), and what every
screen shares (`ui/screens`, which draws the Preferences pill). The highest shared module: every feature depends on
it, and through it on the rest. Each package's rules are in its own `CLAUDE.md`.
