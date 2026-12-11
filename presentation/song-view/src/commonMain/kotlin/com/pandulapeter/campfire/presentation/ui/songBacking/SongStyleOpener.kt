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
 * How the song editor's Visual pane opens the sheets of the song's styles ([SongStyleSheets]): from a part's style
 * chip, its Styles row, and a part's sheet, so that a song's styles are picked and edited in one way wherever it offers
 * them. Song details only plays them.
 */
interface SongStyleOpener {

    /** The song's styles for the section at [place]: its style picked among them, edited, or a new one started. */
    fun openStyles(place: BackingPlace)

    /**
     * The style sheet on the song's style named [styleName], or on the song's own style where null, which a song playing
     * the automatic style is given one in.
     */
    fun openSongStyle(styleName: String?)

    /** The start-from picker of a new style of the song's, made for no section, then its style sheet. */
    fun startSongStyle()

    /**
     * Edits the styles in place of their sheets through [editor] ([SongBackingControls.inPlace]), or in their sheets
     * again where null; while it is set, a section's styles opened ([openStyles]) make its style the one edited too.
     */
    fun editStylesInPlace(editor: ((SongStyleOpening) -> Unit)?)
}

/** The [SongStyleOpener] of the song edited, provided by the song editor around its Visual pane; none elsewhere. */
val LocalSongStyleOpener = staticCompositionLocalOf<SongStyleOpener?> { null }
