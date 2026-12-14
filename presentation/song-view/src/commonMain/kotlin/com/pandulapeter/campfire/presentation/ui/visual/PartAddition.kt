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

/** What the Visual pane adds after a part ([VisualSongActions.onAdded]). */
@Immutable
internal sealed interface PartAddition {

    /** A note on a line of its own, its sheet opened first for its words. */
    data object Note : PartAddition

    /** A grid of bars labelled [label], as Add bars writes one. */
    data class Bars(val label: String?) : PartAddition

    /** The environment [lines] write (a tab's empty staff, a tune's header), [kind] naming it in the breadcrumb. */
    data class Written(val lines: List<String>, val kind: String) : PartAddition
}
