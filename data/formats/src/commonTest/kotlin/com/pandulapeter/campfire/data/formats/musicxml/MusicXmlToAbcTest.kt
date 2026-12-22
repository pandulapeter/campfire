/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is kept of a score with more in it than the app draws. */
class MusicXmlToAbcTest {

    @Test
    fun `a score of too many parts keeps the sung one and the marks of its first`() {
        val mark = "<direction><direction-type><rehearsal>B</rehearsal></direction-type></direction>"
        val sung = List(BARS) { note(more = "<lyric><text>la</text></lyric>") }
        // The first part takes more voices than there is room for, so its mark has to stand over another's.
        val crowded = List(BARS) { mark + (1..40).joinToString("<backup><duration>4</duration></backup>") { voice -> note(voice = voice) } }
        val tune = write(listOf(crowded) + List(38) { List(BARS) { note() } } + listOf(sung))

        val voices = tune.abc.lines().filter { it.startsWith("V:") }
        assertEquals(32, voices.size)
        assertTrue("Part 39" in voices.last(), voices.last())
        assertFalse(voices.any { "\"Part 0\"" in it })
        assertEquals(8, tune.leftOutPartCount)
        assertTrue("w: la" in tune.abc)
        assertTrue("\"^B\"" in tune.abc.lines().first { it.startsWith("[V:1]") })
    }

    @Test
    fun `a part with chord symbols is kept before one without`() {
        val chords = List(BARS) { "<harmony><root><root-step>C</root-step></root><kind>major</kind></harmony>" + note() }
        val tune = write(List(39) { List(BARS) { note() } } + listOf(chords))

        assertTrue(tune.abc.lines().last { it.startsWith("V:") }.contains("Part 39"))
    }

    @Test
    fun `a score that fits keeps every part`() {
        assertEquals(0, write(List(32) { List(BARS) { note() } }).leftOutPartCount)
    }

    @Test
    fun `a part too long on its own is left out and the ones that fit are kept`() {
        val long = List(1_000) { note(length = 1, more = "<lyric><text>la</text></lyric>").repeat(16) }
        val short = List(1_000) { note() }
        val tune = write(listOf(long, short))

        assertEquals(1, tune.leftOutPartCount)
        assertEquals(1, tune.abc.lines().count { it.startsWith("V:") })
        assertFalse("w: la" in tune.abc)
    }

    @Test
    fun `a tune a little too long loses its last part in rank`() {
        // Each part alone is a third and more of the longest tune.
        val bars = List(300) { note(length = 1).repeat(16) }
        val sung = bars.mapIndexed { index, bar -> if (index == 0) note(length = 1, more = "<lyric><text>la</text></lyric>") + note(length = 1).repeat(15) else bar }
        val tune = write(listOf(bars, bars, sung))

        assertEquals(1, tune.leftOutPartCount)
        assertEquals(listOf("Part 0", "Part 2"), tune.abc.lines().filter { it.startsWith("V:") }.map { it.substringAfter('"').substringBefore('"') })
        assertTrue(tune.abc.length <= MusicXmlToAbc.MAX_TUNE_LENGTH)
    }

    @Test
    fun `a score too long for even one part is no tune`() {
        assertNull(MusicXmlToAbc.write(read(listOf(List(25_001) { "" }))))
    }

    @Test
    fun `verses too many for a tune are no tune rather than cut`() {
        val lyrics = (1..30_000).joinToString("") { "<lyric number=\"$it\"><text>a</text></lyric>" }

        assertNull(MusicXmlToAbc.write(read(listOf(listOf(note(more = lyrics))))))
    }

    @Test
    fun `a part of many voices over many bars takes time in proportion to its text`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        assertTakesTimeInProportion(
            wholeSize = 6_400,
            inputOf = { size ->
                read(listOf(List(size) { index -> if (index == 0) (1..size).joinToString("") { note(voice = it) } else "" }))
            },
            read = { score -> MusicXmlToAbc.write(score) },
        )
    }

    private fun write(parts: List<List<String>>) = assertNotNull(MusicXmlToAbc.write(read(parts)))

    /** Each of [parts] is what is in its measures, one after the other, called by its place. */
    private fun read(parts: List<List<String>>) = assertNotNull(
        MusicXmlReader.read(
            buildString {
                append("<score-partwise><part-list>")
                parts.indices.forEach { append("<score-part id=\"P$it\"><part-name>Part $it</part-name></score-part>") }
                append("</part-list>")
                parts.forEachIndexed { index, measures ->
                    append("<part id=\"P$index\">")
                    measures.forEachIndexed { number, measure -> append("<measure>${if (number == 0) DIVISIONS else ""}$measure</measure>") }
                    append("</part>")
                }
                append("</score-partwise>")
            },
        ),
    )

    private fun note(length: Int = 4, voice: Int = 1, more: String = "") =
        "<note><pitch><step>C</step><octave>4</octave></pitch><duration>$length</duration><voice>$voice</voice>$more</note>"

    private companion object {
        const val BARS = 3
        const val DIVISIONS = "<attributes><divisions>4</divisions></attributes>"
    }
}
