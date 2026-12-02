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

import androidx.compose.animation.core.snap
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The fades are launched on the test's background scope and never run, so a fold is only saved where it is said to be at once. */
class FoldStageTest {

    @Test
    fun `an unfold is saved at once`() = runTest {
        val stage = FoldStage(backgroundScope)
        val saved = mutableListOf<String>()
        stage.toggle(key = VERSE, isCollapsed = true, spec = snap()) { saved += VERSE }
        assertEquals(listOf(VERSE), saved)
    }

    @Test
    fun `a fold fades out before it is saved`() = runTest {
        val stage = FoldStage(backgroundScope)
        val saved = mutableListOf<String>()
        stage.toggle(key = VERSE, isCollapsed = false, spec = snap()) { saved += VERSE }
        assertEquals(emptyList(), saved)
        assertTrue(stage.isHiding(VERSE))
    }

    @Test
    fun `a second toggle while a fold fades out keeps it unfolded`() = runTest {
        val stage = FoldStage(backgroundScope)
        val saved = mutableListOf<String>()
        stage.toggle(key = VERSE, isCollapsed = false, spec = snap()) { saved += VERSE }
        stage.toggle(key = VERSE, isCollapsed = false, spec = snap()) { saved += VERSE }
        assertEquals(emptyList(), saved)
    }

    @Test
    fun `folding another section saves the fold fading out at once and keeps it hidden until it is shown`() = runTest {
        val stage = FoldStage(backgroundScope)
        val saved = mutableListOf<String>()
        stage.toggle(key = VERSE, isCollapsed = false, spec = snap()) { saved += VERSE }
        stage.toggle(key = CHORUS, isCollapsed = false, spec = snap()) { saved += CHORUS }
        assertEquals(listOf(VERSE), saved)
        assertEquals(0f, stage.alphaOf(VERSE))
        stage.forgetShown(setOf(VERSE))
        assertFalse(stage.isHiding(VERSE))
        assertTrue(stage.isHiding(CHORUS))
    }

    private companion object {
        const val VERSE = "verse#1"
        const val CHORUS = "chorus#1"
    }
}
