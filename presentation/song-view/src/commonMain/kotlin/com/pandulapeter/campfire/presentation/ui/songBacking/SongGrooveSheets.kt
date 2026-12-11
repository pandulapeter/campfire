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
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController

/**
 * The sheets of a section's groove the song editor's Visual pane opens ([SongGrooveOpener]): the song's grooves
 * ([SongGroovesHost]), the start-from picker of a new one ([SongGrooveStartHost]), and the groove sheet either opens
 * ([SongGrooveSheetHost]), each reading and writing the song through [writes]. No song is named under their titles: the
 * editor is about one song, named in its bar.
 */
@Composable
fun SongGrooveSheets(
    controls: SongBackingControls?,
    grooves: BackingGrooves,
    writes: SongGrooveWrites,
    controller: MetronomeController,
) {
    SongGroovesHost(controls, writes)
    SongGrooveStartHost(controls, grooves)
    SongGrooveSheetHost(controls, grooves, writes, controller)
}
