/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProCaretDirectivesTest {

    /** The text without its `¦`, and where the `¦` stood: the caret. */
    private fun caretIn(marked: String) = marked.replace("¦", "") to marked.indexOf('¦')

    private fun partText(marked: String, name: String?): String? {
        val (text, caret) = caretIn(marked)
        val part = ChordProCaretDirectives.at(text, caret)?.part(name) ?: return null
        return text.substring(part.start, part.end)
    }

    private fun kindAt(marked: String): Kind? {
        val (text, caret) = caretIn(marked)
        return ChordProCaretDirectives.at(text, caret)?.kind
    }

    @Test
    fun `each backing directive is read whatever its spelling and no other`() {
        assertEquals(Kind.BACKING, kindAt("{x_campfire_backing: funk}¦"))
        assertEquals(Kind.BACKING, kindAt("¦{meta: x_campfire_backing funk}"))
        assertEquals(Kind.GROOVE, kindAt("{x_campfire_start_of_groove: label=\"A\"¦}"))
        assertEquals(Kind.SUNG_OVER, kindAt("{x_campfire_over: ¦Intro}"))
        assertEquals(Kind.TRACK, kindAt("  {x_campfire_track: kick: x . ¦x .}"))
        assertEquals(Kind.FILL, kindAt("{x_campfire_fill: kick: x x ¦x x}"))
        assertNull(kindAt("{x_campfire_end_of_groove}¦"))
        assertNull(kindAt("{x_campfire_groove: A}¦"))
        assertNull(kindAt("{x_campfire_style: name=\"A\"¦}"))
        assertNull(kindAt("{x_campfire_bars: ¦Intro}"))
        assertEquals(Kind.GRID_START, kindAt("{sog: Chorus}¦"))
        assertEquals(Kind.TIME, kindAt("{time: 3/4¦}"))
        assertNull(kindAt("{meta: x_campfire_backingtrack funk}¦"))
        assertNull(kindAt("{start_of_verse}¦"))
        assertNull(kindAt("Just [G]words¦"))
    }

    @Test
    fun `the value of each part is found where it is written`() {
        assertEquals("funk", partText("{meta: x_campfire_backing funk}¦", null))
        assertEquals("Driving rock", partText("{x_campfire_start_of_groove: Driving rock}¦", null))
        assertEquals("6/8", partText("{x_campfire_start_of_groove: label=\"A\" time='6/8' swing=0.5}¦", "time"))
        assertEquals("0.5", partText("{x_campfire_start_of_groove: label=\"A\" time='6/8' swing=0.5}¦", "swing"))
        assertEquals("Chorus", partText("{start_of_grid: 2 Chorus}¦", null))
        assertEquals("folk", partText("{start_of_grid: label=\"Chorus\" x_campfire_backing=\"folk\"}¦", "x_campfire_backing"))
        assertEquals("2", partText("{x_campfire_over: name=\"Intro\" times=\"2\"}¦", "times"))
        assertEquals("x . | . x", partText("{x_campfire_track: kick: x . | . x ; volume=\"0.8\"}¦", null))
        assertEquals("3/4", partText("{time:  3/4 }¦", null))
    }

    @Test
    fun `a caret at a value’s edges stands in it — one past its quote does not`() {
        val text = "{x_campfire_over: name=\"Intro\" backing=\"folk\"}"
        val directive = ChordProCaretDirectives.at(text, 0)!!
        val backing = directive.part("backing")!!
        assertEquals("backing", directive.partAt(backing.start)?.name)
        assertEquals("backing", directive.partAt(backing.end)?.name)
        assertNull(directive.partAt(backing.end + 1))
    }

    @Test
    fun `an empty value is a place to write one`() {
        val (text, caret) = caretIn("{time}¦")
        val part = ChordProCaretDirectives.at(text, caret)!!.part(null)!!
        assertEquals(text.indexOf('}'), part.start)
        assertEquals(": ", part.opening)
        val (meta, metaCaret) = caretIn("{meta: x_campfire_backing}¦")
        assertEquals(" ", ChordProCaretDirectives.at(meta, metaCaret)!!.part(null)!!.opening)
    }
}
