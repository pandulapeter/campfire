/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongGrooveMergeTest {

    private val lines = listOf(
        "{title: Song}",
        "{x_campfire_start_of_groove: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_groove}",
        "",
        "{start_of_grid: label=\"Verse\"}",
        "{x_campfire_groove: Pad}",
        "| C . . . |",
        "{end_of_grid}",
        "",
        "{start_of_verse}",
        "[C]Words here",
        "{end_of_verse}",
        "",
        "{start_of_grid: label=\"Chorus\"}",
        "| F . . . |",
        "{end_of_grid}",
    )
    private val base = lines.joinToString("\n")

    private fun edited(vararg changes: Pair<Int, String?>, insertions: Map<Int, List<String>> = emptyMap()): String {
        val replaced = changes.toMap()
        return lines.flatMapIndexed { index, line ->
            insertions[index].orEmpty() + listOfNotNull(if (index in replaced) replaced[index] else line)
        }.joinToString("\n")
    }

    @Test
    fun `a lyric fix far from the groove edited merges with it`() {
        val ours = edited(2 to "{x_campfire_track: pad: ~ . ~ .}")
        val theirs = edited(11 to "[C]Words there")
        assertEquals(edited(2 to "{x_campfire_track: pad: ~ . ~ .}", 11 to "[C]Words there"), linesMerged(base, ours, theirs))
    }

    @Test
    fun `a tempo added to the header merges with a groove line added inside a grid`() {
        val ours = edited(insertions = mapOf(15 to listOf("{x_campfire_groove: Pad}")))
        val theirs = edited(insertions = mapOf(1 to listOf("{tempo: 90}")))
        val merged = assertNotNull(linesMerged(base, ours, theirs))
        assertEquals(edited(insertions = mapOf(1 to listOf("{tempo: 90}"), 15 to listOf("{x_campfire_groove: Pad}"))), merged)
    }

    @Test
    fun `the same track line changed on both sides does not merge`() {
        assertNull(linesMerged(base, edited(2 to "{x_campfire_track: pad: ~ .}"), edited(2 to "{x_campfire_track: pad: . ~}")))
    }

    @Test
    fun `an insertion on each side at the same place does not merge`() {
        assertNull(linesMerged(base, edited(insertions = mapOf(9 to listOf("{comment: a}"))), edited(insertions = mapOf(9 to listOf("{comment: b}")))))
    }

    @Test
    fun `a change on the line right after one the sheet changed does not merge`() {
        assertNull(linesMerged(base, edited(2 to "{x_campfire_track: pad: ~ .}"), edited(3 to "{x_campfire_end_of_groove} ")))
    }

    @Test
    fun `a file of Windows line endings keeps them`() {
        val crlf = base.replace("\n", "\r\n")
        val ours = crlf.replace("pad: ~", "pad: ~ .")
        val theirs = crlf.replace("Words here", "Words there")
        assertEquals(base.replace("pad: ~", "pad: ~ .").replace("Words here", "Words there").replace("\n", "\r\n"), linesMerged(crlf, ours, theirs))
    }

    @Test
    fun `the same change on both sides merges into nothing garbled`() {
        val both = edited(2 to "{x_campfire_track: pad: ~ .}")
        linesMerged(base, both, both)?.let { assertEquals(both, it) }
    }

    @Test
    fun `a groove renamed while the other side names it elsewhere is not written`() {
        val ours = withGrooveRenamed(base, from = "Pad", name = "Strings", builtIns = emptyList())
        val theirs = edited(insertions = mapOf(15 to listOf("{x_campfire_groove: Pad}")))
        val merged = assertNotNull(linesMerged(base, ours, theirs))
        assertFalse(isMergeSound(merged, ours, theirs))
        assertEquals(SongGrooveWrite.FileChanged, songGrooveWriteOf(base, base, draft = ours, file = theirs, builtIns = emptyList(), copies = emptyMap()))
    }

    @Test
    fun `a groove removed while the other side names it elsewhere is not sound`() {
        val ours = lines.filterIndexed { index, _ -> index !in 1..4 && index != 6 }.joinToString("\n")
        val theirs = edited(insertions = mapOf(15 to listOf("{x_campfire_groove: Pad}")))
        val merged = assertNotNull(linesMerged(base, ours, theirs))
        assertFalse(isMergeSound(merged, ours, theirs))
    }

    @Test
    fun `a groove of one name added on each side is not sound`() {
        val block = listOf("{x_campfire_start_of_groove: label=\"Keys\"}", "{x_campfire_track: keys: x}", "{x_campfire_end_of_groove}")
        val ours = edited(insertions = mapOf(4 to block))
        val theirs = "$base\n${block.joinToString("\n")}"
        val merged = assertNotNull(linesMerged(base, ours, theirs))
        assertFalse(isMergeSound(merged, ours, theirs))
    }

    @Test
    fun `a lyric fix and a step toggled are sound`() {
        val ours = edited(2 to "{x_campfire_track: pad: ~ . ~ .}")
        val theirs = edited(11 to "[C]Words there")
        assertTrue(isMergeSound(assertNotNull(linesMerged(base, ours, theirs)), ours, theirs))
    }
}
