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
 * The sheets of a section's groove, the same on song details and in the song editor: the song's grooves
 * ([SongGroovesHost]), the start-from picker of a new one ([SongGrooveStartHost]), and the groove sheet either opens
 * ([SongGrooveSheetHost]), each naming the song under its title ([subtitle]) and reading and writing it through [writes].
 *
 * @param canSaveAsNew Whether the groove sheet keeps its groove as a library groove too (the song editor's), whose
 *   questions the caller hosts (`GrooveSavingHost`).
 */
@Composable
fun SongGrooveSheets(
    controls: SongBackingControls?,
    grooves: BackingGrooves,
    writes: SongGrooveWrites,
    controller: MetronomeController,
    subtitle: String,
    canSaveAsNew: Boolean,
) {
    SongGroovesHost(controls, writes, subtitle)
    SongGrooveStartHost(controls, grooves, subtitle)
    SongGrooveSheetHost(controls, grooves, writes, controller, subtitle, canSaveAsNew)
}
