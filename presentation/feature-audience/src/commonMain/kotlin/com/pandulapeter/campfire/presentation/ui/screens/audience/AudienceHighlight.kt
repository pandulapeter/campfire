/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.ui.util.lerp

/**
 * Which of the [sectionCount] sections of one page stand out as they are played, the others fading to [resting]. With none
 * played all of them are as bright. Only how much of a section is seen changes, never where or how large it is.
 */
@Stable
internal class AudienceHighlight(private val sectionCount: Int, private val resting: Float) {

    private var from = FloatArray(sectionCount) { 1f }
    private var to = from
    private val progress = Animatable(1f)

    /** How much of the section of index [section] is seen now, all of what is in no section (null). */
    fun alphaOf(section: Int?) = if (section == null) 1f else lerp(from[section], to[section], progress.value)

    /** Has [sections] stand out at once, as a page comes in. */
    suspend fun set(sections: List<Int>) {
        to = alphasWith(sections)
        progress.snapTo(1f)
    }

    /** Has [sections] stand out from now on, from however far the last change has got. */
    suspend fun moveTo(sections: List<Int>) {
        val next = alphasWith(sections)
        if (!next.contentEquals(to)) {
            from = FloatArray(sectionCount) { alphaOf(it) }
            to = next
            progress.snapTo(0f)
        }
        progress.animateTo(1f, tween(MOVE_MILLISECONDS, easing = FastOutSlowInEasing))
    }

    private fun alphasWith(played: List<Int>) = FloatArray(sectionCount) { if (played.isEmpty() || it in played) 1f else resting }

    private companion object {
        /** Quick enough to be over before the first word of the section it leads to is sung out. */
        const val MOVE_MILLISECONDS = 320
    }
}
