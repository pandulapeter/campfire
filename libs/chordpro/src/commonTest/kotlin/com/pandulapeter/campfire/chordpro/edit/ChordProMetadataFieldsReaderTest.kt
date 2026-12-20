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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import kotlin.test.Test
import kotlin.test.assertEquals

/** [ChordProMetadataFields.set] for one reader: a guitarist writing the capo or the tempo they read. */
class ChordProMetadataFieldsReaderTest {

    private fun capoSaved(text: String, capo: Int?) = ChordProMetadataFields.set(text, mapOf(Field.CAPO to capo?.toString()), GUITAR)

    private fun capoReadBy(text: String, selectors: List<String>) =
        ChordProParser.parseMetadata(ChordProConditionals.resolved(text, selectors)).capo ?: 0

    /** The capo the guitarist, the ukulele player, and a reader of neither read in [text]. */
    private fun capos(text: String) = Triple(capoReadBy(text, GUITAR), capoReadBy(text, UKULELE), capoReadBy(text, emptyList()))

    @Test
    fun `a capo written for the guitar is the line a guitarist’s capo rewrites`() {
        val written = capoSaved("{title: S}\n{capo-guitar: 5}\n[G]la\n", 3)
        assertEquals("{title: S}\n{capo-guitar: 3}\n[G]la\n", written)
        assertEquals(Triple(3, 0, 0), capos(written))
    }

    @Test
    fun `the other instruments’ lines stay as they are`() {
        val written = capoSaved("{title: S}\n{key: G}\n{capo-guitar: 5}\n{capo-ukulele: 0}\n[G]la\n", 3)
        assertEquals("{title: S}\n{key: G}\n{capo-guitar: 3}\n{capo-ukulele: 0}\n[G]la\n", written)
        assertEquals(Triple(3, 0, 0), capos(written))
    }

    @Test
    fun `a capo the guitarist reads from the plain line rewrites the plain line and keeps the guitar’s`() {
        val written = capoSaved("{title: S}\n{capo: 1}\n{capo-guitar: 5}\n[G]la\n", 3)
        assertEquals("{title: S}\n{capo: 3}\n{capo-guitar: 5}\n[G]la\n", written)
        assertEquals(Triple(3, 3, 3), capos(written))
    }

    @Test
    fun `a guitar’s line before the plain one is the guitarist’s and the plain one stays everyone else’s`() {
        val written = capoSaved("{title: S}\n{capo-guitar: 5}\n{capo: 1}\n[G]la\n", 3)
        assertEquals("{title: S}\n{capo-guitar: 3}\n{capo: 1}\n[G]la\n", written)
        assertEquals(Triple(3, 1, 1), capos(written))
    }

    @Test
    fun `a guitar’s line above the header is rewritten where it stands`() {
        val written = capoSaved("{capo-guitar: 5}\n{title: S}\n{artist: A}\n[G]la\n", 3)
        assertEquals("{capo-guitar: 3}\n{title: S}\n{artist: A}\n[G]la\n", written)
        assertEquals(Triple(3, 0, 0), capos(written))
    }

    @Test
    fun `a plain capo is rewritten for everyone`() {
        val written = capoSaved("{title: S}\n{capo: 2}\n[G]la\n", 3)
        assertEquals("{title: S}\n{capo: 3}\n[G]la\n", written)
        assertEquals(Triple(3, 3, 3), capos(written))
    }

    @Test
    fun `a guitarist reading no capo gets a plain line after the other instruments’ so theirs still come first`() {
        val written = capoSaved("{title: S}\n{capo-ukulele: 5}\n[G]la\n", 3)
        assertEquals("{title: S}\n{capo-ukulele: 5}\n{capo: 3}\n[G]la\n", written)
        assertEquals(Triple(3, 5, 3), capos(written))
    }

    @Test
    fun `a guitar’s capo taken off leaves the plain capo to the others`() {
        assertEquals("{title: S}\n[G]la\n", capoSaved("{title: S}\n{capo-guitar: 5}\n[G]la\n", null))
        val beforePlain = capoSaved("{title: S}\n{capo-guitar: 5}\n{capo: 1}\n[G]la\n", null)
        assertEquals("{title: S}\n{capo-guitar: 0}\n{capo: 1}\n[G]la\n", beforePlain)
        assertEquals(Triple(0, 1, 1), capos(beforePlain))
    }

    @Test
    fun `a plain capo taken off where the guitar’s line comes after it is written as zero`() {
        val written = capoSaved("{title: S}\n{capo: 1}\n{capo-guitar: 5}\n[G]la\n", null)
        assertEquals("{title: S}\n{capo: 0}\n{capo-guitar: 5}\n[G]la\n", written)
        assertEquals(Triple(0, 0, 0), capos(written))
    }

    @Test
    fun `a tempo written for the guitar is the line a guitarist’s tempo rewrites`() {
        val text = "{title: S}\n{tempo-guitar: 100}\n[G]la\n{tempo: 60}\n[C]la\n"
        val written = ChordProMetadataFields.set(text, mapOf(Field.TEMPO to "97"), GUITAR)
        assertEquals("{title: S}\n{tempo-guitar: 97}\n[G]la\n{tempo: 60}\n[C]la\n", written)
        assertEquals("97", ChordProParser.parseMetadata(ChordProConditionals.resolved(written, GUITAR)).tempo)
        assertEquals("60", ChordProParser.parseMetadata(ChordProConditionals.resolved(written, UKULELE)).tempo)
    }

    @Test
    fun `a song read as written is edited as before`() {
        val text = "{title: S}\n{capo: 1}\n{capo: 2}\n{capo-guitar: 5}\n[G]la\n"
        assertEquals(ChordProMetadataFields.set(text, mapOf(Field.CAPO to "3")), ChordProMetadataFields.set(text, mapOf(Field.CAPO to "3"), null))
        assertEquals("{title: S}\n{capo: 3}\n{capo-guitar: 5}\n[G]la\n", ChordProMetadataFields.set(text, mapOf(Field.CAPO to "3")))
    }

    private companion object {
        val GUITAR = listOf("guitar")
        val UKULELE = listOf("ukulele")
    }
}
