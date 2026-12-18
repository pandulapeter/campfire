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
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleSheets
import com.pandulapeter.campfire.presentation.ui.workbench.StyleSavingHost

/**
 * The sheets of the song's styles ([SongStyleSheets]) over the editor's field ([EditorStyleWrites]), hosted by the
 * Visual pane, the one place a song's styles are picked and edited. Their style sheet keeps its style as a library
 * style too (Save style as new…, as the Visual pane's side panel and Ctrl / Cmd + Shift + S do), whose questions are
 * asked here ([StyleSavingHost]), after the sheets, so that they stand over the style sheet that asked.
 */
@Composable
internal fun EditorStyleSheets(backing: EditorBacking) {
    SongStyleSheets(
        controls = backing.songControls,
        styles = backing.styles,
        writes = backing.styleWrites,
        controller = backing.controller,
        tabs = backing.session.tabs,
        tunes = backing.session.tunes,
    )
    StyleSavingHost(styles = backing.styles, isOutOfSong = true)
}
