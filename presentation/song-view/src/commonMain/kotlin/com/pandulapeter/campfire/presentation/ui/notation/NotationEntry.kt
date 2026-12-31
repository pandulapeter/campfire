/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Keeps a song whose sheet music is not engraved yet out of sight as it opens, until its staves stand where the layout
 * wants them, so that it is never seen as ABC source that a staff then replaces, moving the song under it. It is laid out
 * meanwhile, which is what tells its tunes their column ([NotationPlacement]).
 *
 * Decided once, by [SongNotations.isAwaited] of its [notations] in the composition the song opens in: a song with no tune, or
 * with every tune kept ([NotationCache]), is never held, and one on screen is never hidden again, whatever is engraved
 * later. Engravings that take longer than [MAX_HOLD_NANOS] are not waited for: the song then shows their text, and the
 * staves replace it as they arrive. Once there are staves, what is still engraved is the column they fill, each step of
 * which may set the page in another number of columns, so that is waited out, up to [MAX_COLUMN_SEARCH_NANOS].
 */
@Composable
internal fun Modifier.appearingOnceEngraved(notations: SongNotations): Modifier {
    val isHeld = remember { notations.isAwaited }
    if (!isHeld) return this
    val alpha = remember { Animatable(0f) }
    val latestNotations by rememberUpdatedState(notations)
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        var elapsed = 0L
        // A staff that landed may be given another column by the layout it changed, which asks for it again a frame later.
        var settledFrames = 0
        while (settledFrames < SETTLED_FRAMES && elapsed < if (latestNotations.hasStaves) MAX_COLUMN_SEARCH_NANOS else MAX_HOLD_NANOS) {
            elapsed = withFrameNanos { it } - start
            settledFrames = if (latestNotations.isAwaited) 0 else settledFrames + 1
        }
        alpha.animateTo(targetValue = 1f, animationSpec = fade)
    }
    return graphicsLayer { this.alpha = alpha.value }
}

/** About as long as the enter transition, under which a page still empty reads as the screen arriving. */
private const val MAX_HOLD_NANOS = 300_000_000L

/** Room for every engraving of a search for the widest column ([MAX_BOUNDARY_PROBES]), a few frames each. */
private const val MAX_COLUMN_SEARCH_NANOS = 1_000_000_000L
private const val SETTLED_FRAMES = 2
