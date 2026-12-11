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

import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * How the song editor's Visual pane opens the sheets of the song's grooves ([SongGrooveSheets]): from a part's groove
 * chip, its Grooves row, and a part's sheet, so that a song's grooves are picked and edited in one way wherever it offers
 * them. Song details only plays them.
 */
interface SongGrooveOpener {

    /** The song's grooves for the section at [place]: its groove picked among them, edited, or a new one started. */
    fun openGrooves(place: BackingPlace)

    /**
     * The groove sheet on the song's groove named [groove], or on the song's own groove where null, which a song playing
     * the automatic style is given one in.
     */
    fun openSongGroove(groove: String?)

    /** The start-from picker of a new groove of the song's, made for no section, then its groove sheet. */
    fun startSongGroove()

    /**
     * Edits the grooves in place of their sheets through [editor] ([SongBackingControls.inPlace]), or in their sheets
     * again where null; while it is set, a section's grooves opened ([openGrooves]) make its groove the one edited too.
     */
    fun editGroovesInPlace(editor: ((SongGrooveOpening) -> Unit)?)
}

/** The [SongGrooveOpener] of the song edited, provided by the song editor around its Visual pane; none elsewhere. */
val LocalSongGrooveOpener = staticCompositionLocalOf<SongGrooveOpener?> { null }
