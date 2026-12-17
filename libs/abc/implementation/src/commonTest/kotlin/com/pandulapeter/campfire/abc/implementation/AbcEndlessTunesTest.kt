/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRendering
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.measureTimedValue

/**
 * Tunes abc2svg would never finish, in the real engine of each platform: the ones the host can tell are refused where
 * they stand, at once, and the rest are given up after the engine's time limit, twice per text.
 */
class AbcEndlessTunesTest {

    private val renderer = AbcRendererImpl()

    @Test
    fun `a note length divided by zero is refused where it stands whatever the text around it`() = runTest {
        assertRefusedAt("C/0 z//00 [CE]/0 {c/0}D|", 3 to 1, 3 to 5, 3 to 14, 3 to 19)
        // abc2svg reads each of these as music, though an unclosed quote, decoration, or field looks like it hides the note.
        assertRefusedAt("C ! D/0 E|", 3 to 5)
        assertRefusedAt("C \"abc D/0 E|", 3 to 8)
        assertRefusedAt("[C:D/0 E|", 3 to 4)
        assertRefusedAt("   E: D/0 E|", 3 to 7)
        assertRefusedAt("\"a\\\"b\" D/0 E|", 3 to 8)
        assertRefusedAt("C \\% D/0 E|", 3 to 5)
        assertRefusedAt("C ![L:1/4] D/0|", 3 to 15)
        assertRefusedAt("%%linebreak !\nC D ! E/0 F|", 4 to 7)
        assertRefusedAt("  %%beginps\n C/0 D|\n%%endps", 4 to 2)
    }

    @Test
    fun `a note length too long to count is refused where it stands`() = runTest {
        assertRefusedAt("C4294967296|", 3 to 1)
        assertRefusedAt("C134217728|", 3 to 1)
        assertRefusedAt("[C65536E]65536|", 3 to 2, 3 to 9)
    }

    @Test
    fun `a voice ending in a transposition after an inline key is refused at the key`() = runTest {
        assertRefusedAt("C D|\n[K:G]d e|\n%%transpose -2", 4 to 0)
        assertRefusedAt("V:1\nC D|\nV:2\n[K:G]E F|\n%%transpose 2", 6 to 0)
        val goingOn = "X:1\nL:1/4\nK:C\nC D|\n[K:G]d e|\n%%transpose -2\nC D|\n"
        assertIs<AbcRendering.Systems>(renderer.render(goingOn, width = 800, transposition = 0))
    }

    @Test
    fun `a pattern with a quantifier that abc2svg would search with is refused where it is named`() = runTest {
        val title = "T:" + "a".repeat(40) + "b"
        listOf(
            "%%select (a+)+$\nX:1\n$title\nK:C\nC|\n",
            "%%tune (a+)+$\n%%scale 1\n%%tune end\nX:1\n$title\nK:C\nC|\n",
            "X:1\n$title\nK:C\n%%voice (a+)+$\n%%scale 1\nC|\n",
        ).forEach { tune ->
            val rendering = assertIs<AbcRendering.Failed>(renderer.render(tune, width = 800, transposition = 0), tune)
            assertEquals(listOf(tune.lines().indexOfFirst { "(a+)+" in it } to 0), rendering.messages.map { it.line to it.column })
            assertIs<AbcPerformance.Failed>(renderer.perform(tune, transposition = 0), tune)
        }
        assertIs<AbcRendering.Systems>(renderer.render("X:1\nK:C\n%%chordnames C:Do,D:Re\n\"C\"C \"D\"D|\n", width = 800, transposition = 0))
    }

    @Test
    fun `a zero or a long number outside a note length is drawn and heard`() = runTest {
        listOf(
            "C/10 D/02 E0/2 F/|",
            "w: 1/0 99999999\n% C/0\n\"C/0\"C !1/0!D [Q:1/4=99]E F % G/0\n%%begintext\nC/0 99999999\n%%endtext",
        ).forEach { body ->
            val tune = "X:1\nT:1/0 99999999\nL:1/4\nK:C\n$body\n"
            assertIs<AbcRendering.Systems>(renderer.render(tune, width = 800, transposition = 0), body)
            assertIs<AbcPerformance.Tunes>(renderer.perform(tune, transposition = 0), body)
        }
    }

    /** [body] under a header of three lines is neither drawn nor heard, and reported at each of [positions] alone. */
    @Test
    fun `a tune still rendering after the time limit fails twice and the engine renders the next`() = runTest(timeout = 1.minutes) {
        // A spacer wider than the line, behind a grace note: abc2svg's line breaking never gets past it at any width.
        val endless = "X:1\nK:C\nb{e}y2000 C\n"
        repeat(2) { assertIs<AbcRendering.Failed>(renderer.render(endless, width = 800, transposition = 0)) }
        val (again, time) = measureTimedValue { renderer.render(endless, width = 800, transposition = 0) }
        assertIs<AbcRendering.Failed>(again)
        assertTrue(time < (AbcScriptEngine.TIME_LIMIT_MILLIS / 2).milliseconds, "The same text took $time again")
        assertIs<AbcRendering.Systems>(renderer.render("X:1\nL:1/4\nK:C\nCDEF|\n", width = 800, transposition = 0))
    }

    private suspend fun assertRefusedAt(body: String, vararg positions: Pair<Int, Int>) {
        val tune = "X:1\nL:1/4\nK:C\n$body\n"
        val rendering = assertIs<AbcRendering.Failed>(renderer.render(tune, width = 800, transposition = 0), body)
        assertEquals(positions.toList(), rendering.messages.map { it.line to it.column }, body)
        assertIs<AbcPerformance.Failed>(renderer.perform(tune, transposition = 0), body)
    }
}
