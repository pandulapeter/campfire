/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import kotlin.test.Test
import kotlin.test.assertEquals

class BackingResolutionTest {

    private fun track(vararg steps: Int) = BackingTrack(null, "kick", BackingPattern.Steps(steps.map { List(it) { BackingStep.Rest } }))

    @Test
    fun `a meter is cut into quarters and eighths and triplets and sixteenths where they are whole numbers`() {
        assertEquals(listOf(4, 8, 12, 16), BackingStyle.resolutionsOf(4, 4))
        assertEquals(listOf(3, 6, 9, 12), BackingStyle.resolutionsOf(3, 4))
        assertEquals(listOf(4, 8, 12, 16), BackingStyle.resolutionsOf(2, 2))
    }

    @Test
    fun `a compound meter is cut into its own steps and never into quarters`() {
        assertEquals(listOf(6, 9, 12), BackingStyle.resolutionsOf(6, 8))
        assertEquals(listOf(12, 18, 24), BackingStyle.resolutionsOf(12, 8))
    }

    @Test
    fun `a style is cut as the most tracks divide into and a tie as the coarsest`() {
        assertEquals(8, BackingStyle("A", listOf(track(4), track(8))).resolution())
        assertEquals(12, BackingStyle("A", listOf(track(3), track(6), track(4))).resolution())
        assertEquals(8, BackingStyle("A", listOf(track(5))).resolution())
        assertEquals(16, BackingStyle("A", listOf(track(16, 8), track(16))).resolution())
    }

    @Test
    fun `a style written in quarters is cut into quarters and one of no quarter bar into eighths`() {
        assertEquals(4, BackingStyle("A", listOf(track(4), track(4))).resolution())
        assertEquals(3, BackingStyle("A", listOf(track(3, 3)), beats = 3).resolution())
        assertEquals(8, BackingStyle("A", listOf(track(1))).resolution())
        assertEquals(8, BackingStyle("A", listOf(track(2), track(1))).resolution())
        assertEquals(8, BackingStyle("A", emptyList()).resolution())
    }

    @Test
    fun `a track the grid cannot edit does not decide the resolution so a picked one stays`() {
        val unknown = BackingTrack(null, "theremin", BackingPattern.Steps(listOf(List(16) { BackingStep.Rest })))
        val unreadable = BackingTrack(null, "kick", BackingPattern.Steps(listOf(List(16) { BackingStep.Unknown("?") })))
        assertEquals(8, BackingStyle("A", listOf(track(8), unknown, unreadable)).resolution())
        assertEquals(8, BackingStyle("A", listOf(track(16), unknown)).atResolution(8).resolution())
    }
}
