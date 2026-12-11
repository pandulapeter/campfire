/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveSheets
import com.pandulapeter.campfire.presentation.ui.workbench.GrooveSavingHost

/**
 * The sheets of the song's grooves, song details' own ([SongGrooveSheets]), over the editor's field ([EditorGrooveWrites]):
 * hosted by whichever pane is shown, the Visual pane or the Preview, one at a time. No song is named under their titles:
 * the editor is about one song, named in its bar. Their groove sheet keeps its groove as a library groove too (Save
 * groove as new…, as the Visual pane's side panel and Ctrl / Cmd + Shift + S do), whose questions are asked here
 * ([GrooveSavingHost]), after the sheets, so that they stand over the groove sheet that asked.
 */
@Composable
internal fun EditorGrooveSheets(backing: EditorBacking) {
    SongGrooveSheets(
        controls = backing.songControls,
        grooves = backing.grooves,
        writes = backing.grooveWrites,
        controller = backing.controller,
        subtitle = "",
        canSaveAsNew = true,
    )
    GrooveSavingHost(grooves = backing.grooves)
}
