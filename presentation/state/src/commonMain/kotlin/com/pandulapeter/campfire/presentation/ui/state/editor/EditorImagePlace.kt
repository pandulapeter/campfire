/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import kotlinx.serialization.Serializable

/**
 * Where the pictures the editor keeps are written into its text ([EditorImageInsertion]): at the caret of the field (its
 * Image button), after a line (the Visual pane's Add → Picture, a line each), or in place of the picture a line draws (a
 * picture's sheet: Replace, or Download of a missing one), its other attributes kept. A line is the field's, counted as
 * it was when the picture was asked for.
 */
@Serializable
sealed interface EditorImagePlace {

    @Serializable
    data object Caret : EditorImagePlace

    @Serializable
    data class After(val line: Int) : EditorImagePlace

    @Serializable
    data class Replacing(val line: Int) : EditorImagePlace
}
