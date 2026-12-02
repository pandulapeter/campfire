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

import kotlin.test.Test
import kotlin.test.assertEquals

class AnchorTravelTest {

    private fun arrival(index: Int, top: Int, vararg shifts: Pair<Int, Int>) = arrivalShift(
        index = index,
        top = top,
        height = 100,
        shifts = shifts.map { (index, shift) -> ItemShift(index = index, shift = shift) },
        previousViewportStart = 0,
        previousViewportEnd = 1000,
    )?.also { assertEquals(false, it.fadesIn) }?.shift

    @Test
    fun `an item below the ones on screen travels up with the last of them`() = assertEquals(400, arrival(index = 5, top = 700, 3 to 400, 4 to 400))

    @Test
    fun `an item below comes in from no higher than the bottom of the screen`() = assertEquals(300, arrival(index = 5, top = 700, 4 to 100))

    @Test
    fun `an item above the ones on screen travels down with the first of them`() = assertEquals(-200, arrival(index = 1, top = 50, 2 to -200, 3 to -200))

    @Test
    fun `an item above comes in from no lower than the top of the screen`() = assertEquals(-150, arrival(index = 1, top = 50, 2 to -10))

    @Test
    fun `an item in among the ones on screen travels with the first one after it and fades in`() = assertEquals(
        ItemArrival(shift = -80, fadesIn = true),
        arrivalShift(
            index = 3,
            top = 500,
            height = 100,
            shifts = listOf(ItemShift(index = 2, shift = -20), ItemShift(index = 4, shift = -80), ItemShift(index = 5, shift = -90)),
            previousViewportStart = 0,
            previousViewportEnd = 1000,
        ),
    )

    @Test
    fun `an item below a list standing still comes in from below the screen`() = assertEquals(300, arrival(index = 5, top = 700, 4 to 0))

    @Test
    fun `an item below a list moving down fades in`() = assertEquals(null, arrival(index = 5, top = 900, 4 to -100))

    @Test
    fun `an item with nothing on screen before it fades in`() = assertEquals(null, arrival(index = 5, top = 900))

    @Test
    fun `an item below travels up at least as far as any of the ones on screen before it`() =
        assertEquals(500, arrival(index = 5, top = 700, 3 to 500, 4 to 400))

    private fun departure(index: Int, top: Int, vararg shifts: Pair<Int, Int>) = departureShift(
        index = index,
        top = top,
        height = 100,
        shifts = shifts.map { (index, shift) -> ItemShift(index = index, shift = shift) },
        viewportStart = 0,
        viewportEnd = 1000,
    )

    @Test
    fun `an item pushed off the bottom travels down with the ones still on screen`() =
        assertEquals(-400, departure(index = 5, top = 700, 3 to -400, 4 to -400))

    @Test
    fun `an item pushed off the bottom ends below the screen`() = assertEquals(-200, departure(index = 5, top = 800, 4 to -50))

    @Test
    fun `an item pushed off the bottom travels down at least as far as any of the ones before it`() =
        assertEquals(-500, departure(index = 5, top = 700, 3 to -500, 4 to -400))

    @Test
    fun `an item pushed off the top travels up with the ones still on screen`() = assertEquals(300, departure(index = 1, top = 50, 2 to 300))

    @Test
    fun `an item pushed off the top ends above the screen`() = assertEquals(150, departure(index = 1, top = 50, 2 to 20))

    @Test
    fun `an item that leaves from among the ones on screen does not travel`() =
        assertEquals(null, departure(index = 3, top = 500, 2 to -100, 4 to -100))

    @Test
    fun `an item below a list moving up does not travel`() = assertEquals(null, departure(index = 5, top = 900, 4 to 100))

    @Test
    fun `the items of a batch all travel as far as the farthest of them`() = assertEquals(-526, farthestShift(listOf(-376, -526, -410), shared = null))

    @Test
    fun `an item decided after the others of its batch travels as far as they do`() =
        assertEquals(-526, farthestShift(listOf(-376), shared = -526))

    @Test
    fun `an item that would travel farther than its batch takes the batch with it`() =
        assertEquals(-600, farthestShift(listOf(-600), shared = -526))

    @Test
    fun `a batch with no item travelling yet travels nowhere`() = assertEquals(null, farthestShift(emptyList(), shared = null))
}
