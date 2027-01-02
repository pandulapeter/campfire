/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordProRequirementsTest {

    @Test
    fun `a song naming a feature nobody knows yet needs a newer version`() {
        listOf("{x_campfire_requires: holograms}", "{title: A}\n  { X_Campfire_Requires : a, b }  \n[C]La", "{title: A}\r\n{x_campfire_requires: a}\r\n").forEach {
            assertTrue(ChordProRequirements.needsNewerVersion(it), it)
        }
    }

    @Test
    fun `any other song does not`() {
        listOf("", "{title: A}\n[C]La", "{x_campfire_requires}", "{x_campfire_requires: }", "{x_campfire_requires: a", "{x_campfire_requires: a} b", "{x_campfire_requires: ,}", "# {x_campfire_requires: a}", "{x_campfire_requires_not: a}").forEach {
            assertFalse(ChordProRequirements.needsNewerVersion(it), it)
        }
    }

    @Test
    fun `a line that never closes takes time in proportion to its spaces`() {
        assertTakesTimeInProportion(wholeSize = 262_144, inputOf = { "{x_campfire_requires" + " ".repeat(it) }) { ChordProRequirements.needsNewerVersion(it) }
    }

    @Test
    fun `the line is never read as the words of the song`() {
        val song = "{title: A}\n{x_campfire_requires: holograms}\n[C]La la"

        assertEquals(ChordProParser.parse("{title: A}\n[C]La la").blocks.size, ChordProParser.parse(song).blocks.size)
    }
}
