/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProTabBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The row the editor's Visual pane gives each real tab at its place: its start line names its environment
 * ([ChordProTabBacking.environmentAt]), whose tab is the one played, with its label and the chords named over its staff.
 */
class TabRowsTest {

    @Test
    fun `every real tab’s start line names its own tab - labelled - its bars naming the chords over its staff`() {
        listOf(RealTabs.AMAZING_GRACE, RealTabs.HOUSE_OF_THE_RISING_SUN, RealTabs.THE_LONG_ROAD_NORTH).forEach { text ->
            val starts = text.lines().withIndex().filter { it.value.startsWith("{start_of_tab") }
            val tabs = ChordProTabPlayback.tabsOf(ChordProParser.parse(text), UNTUNED_TAB_READER)
            assertEquals(starts.indices.toList(), starts.map { ChordProTabBacking.environmentsIn(text)[it.index] })
            starts.forEachIndexed { environment, start ->
                val tab = tabs.single { it.environment == environment }
                assertEquals(start.value.substringAfter(": ").removeSuffix("}"), tab.label)
                assertTrue(tab.bars.any { it.chords.chords.isNotEmpty() }, "${tab.label} names no chord over its staff.")
            }
        }
    }
}
