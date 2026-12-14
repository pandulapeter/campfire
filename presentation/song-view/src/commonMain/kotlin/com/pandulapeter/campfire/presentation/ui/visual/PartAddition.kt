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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent

/** What the Visual pane adds after a part ([VisualSongActions.onAdded]), or after a line ([TypedLineEdits.onAdded]). */
@Immutable
internal sealed interface PartAddition {

    /** A note on a line of its own, its sheet opened first for its words. */
    data object Note : PartAddition

    /** A grid of a chart's starting bars, labelled [label]. */
    data class Bars(val label: String?) : PartAddition

    /** A change of [setting] (a tempo, a time signature, a key change) after a line, its sheet opened at once. */
    data class Change(val setting: SongBlockContent.Change.Setting) : PartAddition

    /** The environment [lines] write (a tab's empty staff, a tune's header), [kind] naming it in the breadcrumb. */
    data class Written(val lines: List<String>, val kind: String) : PartAddition
}
