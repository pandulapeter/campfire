/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced

/** The [ListTopFade] of the list around, for its sticky items ([heldAtTopWhilePulled]); none outside a list that has one. */
val LocalListTopFade = staticCompositionLocalOf<ListTopFade?> { null }

/**
 * Keeps the list's sticky item at [index] where it rests in the pinned row while iOS's bounce carries the list up past its
 * end, as a list that scrolls keeps it while its cards go on under it: carried away, it would leave its row empty, with
 * the cards still fading out under the place it left. A header below the row travels with its section and fades out as it
 * comes up under the row ([ListTopFade.headerOpacity]), since a pull pushes no header away. Read while placing
 * ([placedLayer]), so that the pull composes nothing.
 */
@Composable
fun Modifier.heldAtTopWhilePulled(index: Int): Modifier {
    val fade = LocalListTopFade.current ?: return this
    val laidOut = remember { LaidOutTop() }
    return onPlaced { laidOut.top = fade.topOf(it) }
        .placedLayer(read = { fade.heldDistance(index, laidOut.top) to fade.headerOpacity(index, laidOut.top) }) { (held, opacity) ->
            translationY = held.toFloat()
            alpha = opacity
        }
}

/** Where a sticky item is laid out below the top of its list, written as it is placed and read as it is placed again. */
private class LaidOutTop {
    var top = 0f
}
