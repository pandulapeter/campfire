/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CoroutineScope

/**
 * What lets the scroll around a song move it in the very pass that lays it out anew: the glides of its sections
 * ([SectionGlides]) then set off from where each was on the screen rather than from where it was in the song, so the
 * reader sees one move straight to the new places instead of the sections' and then the scroll's.
 */
class SectionGlideCarry {

    internal var glides: SectionGlides? = null

    /** Whether the sections glide to the places the last layout gave them, rather than being there at once. */
    val isGliding get() = glides?.isGliding == true

    /** Tells the glides just begun that the scroll moved everything [by] this much on the screen; to be made up for by them. */
    fun carry(by: IntOffset) {
        if (by != IntOffset.Zero) glides?.carry(by)
    }
}

/** The [SectionGlideCarry] of the scroll a song is in, null where nothing moves it as it is laid out. */
val LocalSectionGlideCarry = staticCompositionLocalOf<SectionGlideCarry?> { null }

/** The song's [SectionGlides], which the [LocalSectionGlideCarry] around it carries. */
@Composable
internal fun rememberSectionGlides(scope: CoroutineScope): SectionGlides {
    val carry = LocalSectionGlideCarry.current
    val glides = remember(scope) { SectionGlides(scope, SongMotionSpec) }
    DisposableEffect(carry, glides) {
        carry?.glides = glides
        onDispose { if (carry?.glides === glides) carry.glides = null }
    }
    return glides
}
