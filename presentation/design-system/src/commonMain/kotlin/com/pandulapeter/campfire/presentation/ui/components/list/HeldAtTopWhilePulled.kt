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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset

/** The [ListTopFade] of the list around, for its sticky items ([heldAtTopWhilePulled]); none outside a list that has one. */
val LocalListTopFade = staticCompositionLocalOf<ListTopFade?> { null }

/**
 * Keeps the list's sticky item at [index] where it is pinned while iOS's bounce carries a list that fits up past its
 * end, as a list that scrolls keeps it while its cards go on under it: carried away, it would leave its row empty, with
 * the cards still fading out under the place it left. Only the pinned one is held; the headers below travel with their
 * sections. Placed down rather than drawn so, so that the offset is read while placing and composes nothing.
 */
@Composable
fun Modifier.heldAtTopWhilePulled(index: Int): Modifier {
    val fade = LocalListTopFade.current ?: return this
    return offset { IntOffset(0, fade.heldDistance(index)) }
}
