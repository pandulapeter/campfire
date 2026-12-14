/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController

/**
 * The sheets of a section's style the song editor's Visual pane opens ([SongStyleOpener]): the song's styles
 * ([SongStylesHost]), the start-from picker of a new one ([SongStyleStartHost]), and the style sheet either opens
 * ([SongStyleSheetHost]), each reading and writing the song through [writes]. No song is named under their titles: the
 * editor is about one song, named in its bar. The style sheet hears the song's tabs as [tabs] reads them, and its ABC
 * tunes as [tunes] heard them (the editor's loop's).
 */
@Composable
fun SongStyleSheets(
    controls: SongBackingControls?,
    styles: BackingStyles,
    writes: SongStyleWrites,
    controller: MetronomeController,
    tabs: TabPlayer?,
    tunes: Map<Int, PlayableTune>,
) {
    SongStylesHost(controls, writes)
    SongStyleStartHost(controls, styles)
    SongStyleSheetHost(controls, styles, writes, controller, tabs, tunes)
}
