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
 * it was when the picture was asked for, and found again by what it held then once the picture arrives (`insertImageLines`),
 * since the field can be edited meanwhile.
 */
@Serializable
sealed interface EditorImagePlace {

    @Serializable
    data object Caret : EditorImagePlace

    /**
     * After the line [line], which read [anchor] (null: written at [line] whatever it holds now); above the text's first
     * line where [line] is -1, [anchor] then null.
     */
    @Serializable
    data class After(val line: Int, val anchor: String? = null) : EditorImagePlace

    /** In place of the picture [src] the line [line] draws (null: whatever picture that line draws now). */
    @Serializable
    data class Replacing(val line: Int, val src: String? = null) : EditorImagePlace
}
