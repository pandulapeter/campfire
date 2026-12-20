/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProSyntaxTest {

    @Test
    fun `a directive is matched by its braces name and colon`() {
        assertEquals(ChordProDirectives.Directive("title", "Song"), ChordProDirectives.matchDirective("{title: Song}"))
        assertEquals(ChordProDirectives.Directive("soc", null), ChordProDirectives.matchDirective("{ soc }"))
        assertEquals(ChordProDirectives.Directive("title", ""), ChordProDirectives.matchDirective("{title: }"))
        assertEquals(ChordProDirectives.Directive("tag", "a}b"), ChordProDirectives.matchDirective("{tag: a}b}"))
    }

    @Test
    fun `a line that only looks like a directive is content`() {
        listOf("", "{", "}", "{}", "{:}", "{title", "title}", "{ti tle: x}", "{title}}", "{cím: x}", "{Verse 2}", "{verse 2}", "{Refrén 2x}").forEach {
            assertNull(ChordProDirectives.matchDirective(it))
        }
    }

    @Test
    fun `a value may be separated from a known name by whitespace alone`() {
        assertEquals(ChordProDirectives.Directive("title", "Wonderwall"), ChordProDirectives.matchDirective("{title Wonderwall}"))
        assertEquals(ChordProDirectives.Directive("start_of_verse", "Verse 1"), ChordProDirectives.matchDirective("{start_of_verse Verse 1}"))
        assertEquals(ChordProDirectives.Directive("meta", "language en"), ChordProDirectives.matchDirective("{meta language en}"))
        assertEquals(ChordProDirectives.Directive("x_note", "hi"), ChordProDirectives.matchDirective("{x_note hi}"))
        assertEquals(ChordProDirectives.Directive("title", "a: b"), ChordProDirectives.matchDirective("{title a: b}"))
    }

    @Test
    fun `the looks the app draws its own way are no lyrics whichever way they are spelled`() {
        val looks = listOf("chorus", "label", "footer", "toc").flatMap { part -> listOf("font", "size", "colour").map { part + it } }
        (looks + "sortartist").forEach { name ->
            assertEquals(ChordProDirectives.Directive(name, "10"), ChordProDirectives.matchDirective("{$name 10}"))
            assertEquals(ChordProDirectives.Directive(name, "10"), ChordProDirectives.matchDirective("{$name: 10}"))
        }
    }

    @Test
    fun `a negated selector names the directive it is written on`() {
        assertEquals(ChordProDirectives.Directive("tag", "Folk"), ChordProDirectives.matchDirective("{tag-guitar!: Folk}"))
    }

    @Test
    fun `the value start is after the colon or after the whitespace`() {
        assertEquals(7, ChordProDirectives.directiveValueStart("{title: X}"))
        assertEquals(7, ChordProDirectives.directiveValueStart("{title X}"))
        assertNull(ChordProDirectives.directiveValueStart("{soc}"))
        assertNull(ChordProDirectives.directiveValueStart("{Verse 2}"))
    }

    @Test
    fun `a label is the value or its label attribute in either quotes or none`() {
        assertEquals("Verse 1", ChordProEnvironments.label("Verse 1"))
        assertEquals("Verse 1", ChordProEnvironments.label("label=\"Verse 1\""))
        assertEquals("Verse 1", ChordProEnvironments.label("label='Verse 1'"))
        assertEquals("Intro", ChordProEnvironments.label("label=Intro"))
        assertEquals("Припев", ChordProEnvironments.label("label=Припев"))
        assertEquals("Verse 1", ChordProEnvironments.label("cc=\"G C\" label=\"Verse 1\""))
        assertEquals("Verse 1", ChordProEnvironments.label("name=v label=\"Verse 1\""))
        assertNull(ChordProEnvironments.label("  "))
        assertNull(ChordProEnvironments.label("label=\"\""))
    }

    @Test
    fun `a label of 0 is kept though ChordPro reads it as false`() {
        assertEquals("0", ChordProEnvironments.label("0"))
        assertEquals("0", ChordProEnvironments.label("label=\"0\""))
    }

    @Test
    fun `a section’s label is kept beside another attribute or a stray word that ChordPro refuses it for`() {
        assertEquals("Solo", ChordProEnvironments.label("shape=\"1+4x2+4\" label=\"Solo\""))
        assertNull(ChordProEnvironments.label("shape=\"1+4x2+4\""))
        assertEquals("Verse", ChordProEnvironments.label("label=\"Verse\" twice"))
        assertEquals("Verse 1", ChordProEnvironments.label("label=\"Verse 1\" foo=\"x\""))
        assertEquals("Verse 1", ChordProEnvironments.label("cc=x name=v label=\"Verse 1\""))
    }

    @Test
    fun `the words ChordPro refuses a section’s label for are found where they stand`() {
        fun stray(value: String) = ChordProEnvironments.strayWords(value).map { value.substring(it) }
        assertEquals(listOf("twice"), stray("label=\"Verse\" twice"))
        assertEquals(listOf("foo=\"x\""), stray(" label=\"Verse 1\"  foo=\"x\""))
        assertEquals(listOf("shape=\"1+4x2+4\""), stray("shape=\"1+4x2+4\" label=\"Solo\""))
        assertEquals(listOf("name=v"), stray("cc=x name=v label=\"Verse 1\""))
        assertEquals(emptyList(), stray("cc=\"G C\" label=\"Verse 1\""))
        assertEquals(emptyList(), stray("name=v label=\"Verse 1\""))
        assertEquals(emptyList(), stray("Verse 1 twice"))
        assertEquals(emptyList(), stray("label=\"Verse 1"))
    }

    @Test
    fun `an unclosed quote runs to the end of the value and is found where it opens`() {
        assertEquals("Verse", ChordProEnvironments.label("label=\"Verse"))
        assertEquals("Verse 1 twice", ChordProEnvironments.label("label='Verse 1 twice"))
        assertEquals(mapOf("label" to "unclosed"), ChordProKeyValues.read("label=\"unclosed", "label"))
        assertEquals(mapOf("cc" to "x", "label" to "a \"b"), ChordProKeyValues.read("cc=x label=\"a \\\"b", "label"))
        assertEquals(listOf(null, 12), ChordProKeyValues.wordsOf("cc=x  label=\"Verse")?.map { it.unclosedQuote })
        assertEquals(listOf(8), ChordProKeyValues.wordsOf("  label=\"Verse")?.map { it.unclosedQuote })
    }

    @Test
    fun `a label attribute is never read inside another attribute’s quoted value`() {
        assertNull(ChordProEnvironments.label("title=\"a label='x'\""))
        assertEquals("x", ChordProEnvironments.label("title=\"a\" label='x'"))
    }

    @Test
    fun `a value is attributes only where a word and an equals sign start it as ChordPro tests it`() {
        assertEquals("label = \"x\"", ChordProEnvironments.label("label = \"x\""))
        assertEquals("label= 'x'", ChordProEnvironments.label("label= 'x'"))
        assertEquals("Verse 1 (key=G)", ChordProEnvironments.label("Verse 1 (key=G)"))
        assertEquals("x", ChordProEnvironments.label("Label=\"y\" label=\"x\""))
        assertNull(ChordProEnvironments.label("Label=\"x\""))
        assertEquals("b", ChordProEnvironments.label("label=\"a\" label=\"b\""))
    }

    @Test
    fun `attribute values are read as ChordPro’s parse_kv reads them`() {
        assertEquals(mapOf("label" to "Say \"hi\""), ChordProKeyValues.read("label=\"Say \\\"hi\\\"\"", "label"))
        assertEquals(mapOf("label" to "a\nb"), ChordProKeyValues.read("label=\"a\\nb\"", "label"))
        assertEquals(mapOf("label" to "a b"), ChordProKeyValues.read("label='a b'", "label"))
        assertEquals(mapOf("shape" to "4", "label" to "Intro"), ChordProKeyValues.read("shape=4 label=Intro", "shape"))
        assertEquals(mapOf("x" to "-1"), ChordProKeyValues.read("x=-1", "label"))
        assertEquals(mapOf("label" to "label=-x"), ChordProKeyValues.read("label=-x", "label"))
        assertEquals(mapOf("label" to "a\"b\"c"), ChordProKeyValues.read("label=a\"b\"c", "label"))
        assertEquals(mapOf("shape" to "4", "Chorus" to "1"), ChordProKeyValues.read("shape=\"4\" Chorus", "shape"))
        assertEquals(mapOf("label" to "A", "border" to "0", "center" to "2"), ChordProKeyValues.read("label=A noborder center center", "label"))
        assertEquals(mapOf("label" to "x", "=" to "1", "'y'" to "1"), ChordProKeyValues.read("label=x = 'y'", "label"))
    }

    @Test
    fun `brackets are paired from the left`() {
        assertEquals(listOf(0..3 to "Am", 7..11 to "G/B"), ChordProDirectives.brackets("[Am]la [G/B]la").map { it.range to it.content })
        assertEquals(listOf(0..4 to "[Am"), ChordProDirectives.brackets("[[Am]").map { it.range to it.content })
        assertEquals(listOf(0..3 to "Am"), ChordProDirectives.brackets("[Am] [C").map { it.range to it.content })
    }

    @Test
    fun `crafted lines cost no more than their length`() {
        // Each is compared with a sixty-fourth of itself: a line read again from every position it might start at grows
        // with its square.
        listOf("{c:", "{title").forEach { start ->
            assertTakesTimeInProportion(wholeSize = 4_000, inputOf = { start + " ".repeat(it) + "x" }) { ChordProDirectives.matchDirective(it) }
            assertNull(ChordProDirectives.matchDirective(start + " ".repeat(4_000) + "x"))
        }
        assertTakesTimeInProportion(wholeSize = 20_000, inputOf = { "a=\"b\" ".repeat(it) + "c" }) { ChordProEnvironments.label(it) }
        assertTakesTimeInProportion(wholeSize = 100_000, inputOf = { "[".repeat(it) }) { ChordProDirectives.brackets(it) }
        assertTrue(ChordProDirectives.brackets("[".repeat(100_000)).isEmpty())
        assertFalse(ChordProDirectives.hasBrackets("[".repeat(100_000)))
    }

    @Test
    fun `the line separator of a file is the one it is written with`() {
        assertEquals("\r", ChordProLines.lineSeparatorOf("a\rb"))
        assertEquals("\n", ChordProLines.lineSeparatorOf("a\nb"))
        assertEquals("\r\n", ChordProLines.lineSeparatorOf("a\r\nb"))
        assertEquals("\r\n", ChordProLines.lineSeparatorOf("a\rb\r\nc"))
    }

    @Test
    fun `a text splits at every kind of line break and a last one starts no line`() {
        assertEquals(listOf("a", "", "b", "c"), ChordProLines.splitLines("a\r\n\nb\rc\n"))
        assertEquals(listOf("", ""), ChordProLines.splitLines("\n\n"))
        assertEquals(listOf(""), ChordProLines.splitLines("\n"))
        assertEquals(listOf(""), ChordProLines.splitLines(""))
    }

    @Test
    fun `every line starts where the offsets say it does`() {
        listOf("", "a", "a\n", "a\r", "a\r\n", "a\rb\nc").forEach { text ->
            val lines = ChordProLines.splitLines(text)
            val starts = ChordProLines.lineStartOffsets(text)
            assertEquals(lines.size, starts.size, text)
            lines.forEachIndexed { index, line ->
                val end = starts.getOrNull(index + 1) ?: text.length
                assertEquals(line, text.substring(starts[index], end).trimEnd('\r', '\n'), text)
            }
        }
    }

    @Test
    fun `words are separated by any space the platform calls one`() {
        assertEquals(
            listOf(ChordProTokens.Word(0..0, "a"), ChordProTokens.Word(2..2, "b"), ChordProTokens.Word(5..5, "c")),
            ChordProTokens.words("a\u00A0b \u00A0c"),
        )
        listOf("", "   ", "\u00A0").forEach { assertTrue(ChordProTokens.words(it).isEmpty(), it) }
    }

    @Test
    fun `a grid separated by non-breaking spaces is still a grid`() {
        assertEquals(
            listOf(GridToken.Bar("|"), GridToken.Chord("Am"), GridToken.Beat, GridToken.Chord("G"), GridToken.Bar("|")),
            ChordProTokens.parseGridTokens("|\u00A0Am\u00A0.\u00A0G\u00A0|"),
        )
    }

    @Test
    fun `the body begins where the parser starts reading a key as a change`() {
        listOf(
            "" to false,
            "# a note" to false,
            "{title: T}" to false,
            "{c-guitar: Intro}" to false,
            "{start_of_verse}" to true,
            "{c: Intro}" to true,
            "la la" to true,
        ).forEach { (line, isBody) ->
            val lines = listOf("{key: }", line, "{key: G}")

            assertEquals(if (isBody) 1 else 3, ChordProHeaderLayout.bodyStartIndex(lines), line)
            assertEquals(if (isBody) null else "G", ChordProParser.parseMetadata(lines.joinToString("\n")).key?.takeIf { it.isNotBlank() }, line)
        }
    }
}
