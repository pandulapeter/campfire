/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.presentation.ui.platform.PictureSource
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace

/**
 * What picks the pictures the Visual pane adds and replaces (Add → Picture, a picture's sheet), as the editor's Image
 * button does: from where the picture menu says ([onPick], [canPickPhotos]), by an address typed ([onLink]), or downloaded
 * from the address a picture names ([onDownload]). Each is kept as a draft picture and written at the place named, its
 * line the draft's; the editor maps it onto its field's.
 */
@Stable
class VisualPicturePick(
    val canPickPhotos: Boolean,
    val onPick: (PictureSource, EditorImagePlace) -> Unit,
    val onLink: (EditorImagePlace) -> Unit,
    val onDownload: (url: String, EditorImagePlace) -> Unit,
)

/**
 * The [VisualPicturePick] of the song editor, outside read only mode. Where nothing provides one (the Backing screen, read
 * only mode), the pane offers no picture to add or replace.
 */
val LocalVisualPicturePick = staticCompositionLocalOf<VisualPicturePick?> { null }
