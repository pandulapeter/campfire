/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class SystemFullscreenFollowerTest {

    private val requests = mutableListOf<Boolean>()
    private var timesLeft = 0

    private fun follower(isFilled: Boolean = false) = SystemFullscreenFollower(isFilled = isFilled, request = { requests += it }, onLeft = { timesLeft++ })

    @Test
    fun `the screen is filled and let go of as the app wants`() {
        val follower = follower()
        follower.follow(true)
        follower.follow(true)
        follower.onSystemChanged(true)
        follower.follow(false)
        follower.onSystemChanged(false)
        assertEquals(listOf(true, false), requests)
        assertEquals(0, timesLeft)
    }

    @Test
    fun `a change is foretold exactly where one is asked for`() {
        listOf(false, true).forEach { isFilled ->
            val follower = follower(isFilled)
            listOf(true, true, false, false, true).forEach { isWanted ->
                val isForetold = follower.asksFor(isWanted)
                val before = requests.size
                follower.follow(isWanted)
                assertEquals(isForetold, requests.size > before)
                if (isForetold) follower.onSystemChanged(isWanted)
            }
        }
        assertEquals(listOf(true, false, true), requests)
    }

    @Test
    fun `the user leaving the full screen is told once and asks for nothing more`() {
        val follower = follower()
        follower.follow(true)
        follower.onSystemChanged(true)
        follower.onSystemChanged(false)
        follower.follow(false)
        assertEquals(listOf(true), requests)
        assertEquals(1, timesLeft)
    }

    @Test
    fun `a window already filling the screen is left as it was`() {
        val follower = follower(isFilled = true)
        follower.follow(true)
        follower.follow(false)
        assertEquals(emptyList(), requests)
        assertEquals(0, timesLeft)
    }

    @Test
    fun `the user leaving a full screen of their own while the app wants one is not sent back into it`() {
        val follower = follower(isFilled = true)
        follower.follow(true)
        follower.onSystemChanged(false)
        assertEquals(emptyList(), requests)
        assertEquals(1, timesLeft)
    }

    @Test
    fun `a change of mind during the system’s animation is asked for once that has ended`() {
        val follower = follower()
        follower.follow(true)
        follower.follow(false)
        assertEquals(listOf(true), requests)
        follower.onSystemChanged(true)
        assertEquals(listOf(true, false), requests)
        follower.follow(true)
        assertEquals(listOf(true, false), requests)
        follower.onSystemChanged(false)
        assertEquals(listOf(true, false, true), requests)
        assertEquals(0, timesLeft)
    }

    @Test
    fun `a refusal ends nothing and the next wish asks again`() {
        val follower = follower()
        follower.follow(true)
        follower.onRefused()
        follower.follow(false)
        assertEquals(0, timesLeft)
        follower.follow(true)
        assertEquals(listOf(true, true), requests)
    }

    @Test
    fun `a full screen the system did not leave is let go of by the next wish`() {
        val follower = follower()
        follower.follow(true)
        follower.onSystemChanged(true)
        follower.follow(false)
        follower.onRefused()
        follower.follow(true)
        follower.follow(false)
        assertEquals(listOf(true, false, false), requests)
        assertEquals(0, timesLeft)
    }

    @Test
    fun `a request carried out is not refused by its time passing`() {
        val follower = follower()
        follower.follow(true)
        follower.onSystemChanged(true)
        follower.onRefused()
        follower.follow(false)
        assertEquals(listOf(true, false), requests)
    }

    @Test
    fun `a full screen the user enters without the app wanting it is the user’s`() {
        val follower = follower()
        follower.follow(false)
        follower.onSystemChanged(true)
        follower.follow(true)
        follower.follow(false)
        follower.onSystemChanged(false)
        assertEquals(emptyList(), requests)
        assertEquals(0, timesLeft)
    }
}
