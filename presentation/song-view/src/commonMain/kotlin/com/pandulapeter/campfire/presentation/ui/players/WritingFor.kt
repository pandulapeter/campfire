/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.players

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Who the song editor writes for (its Who it’s for), one setting for its Text and Visual panes: [selector] is an
 * instrument's id ([playerChoices]), or null for any instrument. What either pane starts (a section, a grid, a comment,
 * a tab, a tune) is written with that selector; nothing already written changes. Never stored: every editor opens on
 * any instrument.
 */
@Stable
class WritingFor(selector: String? = null) {

    var selector by mutableStateOf(selector)
        private set

    /** Makes [selector] who the editor writes for from now on. */
    fun pick(selector: String?) {
        this.selector = selector
        println("Editor: writing for: ${selector ?: "any instrument"}")
    }
}

/** The editor's [WritingFor], kept across a rotation but never past the editor. */
@Composable
fun rememberWritingFor(): WritingFor = rememberSaveable(saver = WRITING_FOR_SAVER) { WritingFor() }

/**
 * The song editor's [WritingFor], for what its Visual pane adds and the control it shows it with. Null where nothing
 * provides one (the Backing screen, whose draft is written for nobody in particular), which writes no selector.
 */
val LocalWritingFor = staticCompositionLocalOf<WritingFor?> { null }

private val WRITING_FOR_SAVER = Saver<WritingFor, String>(save = { it.selector.orEmpty() }, restore = { WritingFor(it.ifEmpty { null }) })
