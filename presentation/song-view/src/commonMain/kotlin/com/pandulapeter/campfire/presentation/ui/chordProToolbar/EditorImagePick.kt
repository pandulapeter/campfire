/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.platform.PictureSource
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace

/**
 * What the editor's Image button does: asks in a menu hanging from it ([menuState]) where from, then picks pictures, or
 * asks for one's address, whose directives arrive at the place handed (the caret, for the button; a line, for the
 * Visual pane) once they are kept as draft pictures (`EditorImages.pickImages`, `EditorImages.downloadImage`). It also holds the Attach button's pick ([onAttach]), the
 * other button that keeps a file on the draft shelf, which goes where the Image button goes (not in read only mode).
 *
 * @param canPickPhotos Whether the menu offers Photos, the platform having a photo library apart from its files.
 * @param menuState Held by the screen rather than the button, since Ctrl / Cmd + Shift + I opens the same menu
 *   ([onShortcut]) from wherever the focus is.
 * @param onPick Picks from the source handed.
 * @param onLink Asks for the address of a picture to download.
 * @param onDownload Downloads the picture at the address handed, as the Visual pane's picture sheet does for one a song
 *   names by its address and does not keep yet.
 * @param onAttach Picks a file to attach to the song (`EditorImages.attach`); null where attachments are switched off,
 *   which leaves the Attach button out.
 */
class EditorImagePick(
    val canPickPhotos: Boolean,
    val menuState: OverflowMenuState,
    val onPick: (PictureSource, EditorImagePlace) -> Unit,
    val onLink: (EditorImagePlace) -> Unit,
    val onDownload: (url: String, EditorImagePlace) -> Unit,
    val onAttach: (() -> Unit)?,
) {

    /**
     * What Ctrl / Cmd + Shift + I does: what a press of the button does. A menu can only hang from a button that is
     * there, so [revealButton] first unfolds the quick button rows it is in; the button brings itself into view as the
     * menu opens.
     */
    fun onShortcut(revealButton: () -> Unit) {
        revealButton()
        menuState.open()
    }
}
