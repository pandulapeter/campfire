/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sections

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SectionKindTest {

    private val hungarian = mapOf(
        SectionKind.INTRO to "Intro",
        SectionKind.VERSE to "Versszak",
        SectionKind.PRE_CHORUS to "Előrefrén",
        SectionKind.CHORUS to "Refrén",
        SectionKind.BRIDGE to "Átvezetés",
        SectionKind.SOLO to "Szóló",
        SectionKind.OUTRO to "Outro",
    )

    @Test
    fun `a label that is a kind’s name in the reader’s language is of that kind`() {
        assertEquals(SectionKind.CHORUS, sectionKindOf("Refrén", hungarian))
        assertEquals(SectionKind.PRE_CHORUS, sectionKindOf(" előrefrén ", hungarian))
    }

    @Test
    fun `a label that is a kind’s name in English is of that kind in any language`() {
        assertEquals(SectionKind.CHORUS, sectionKindOf("Chorus", hungarian))
        listOf("Pre-chorus", "pre_chorus", "Prechorus", "PRE CHORUS").forEach { assertEquals(SectionKind.PRE_CHORUS, sectionKindOf(it, hungarian)) }
    }

    @Test
    fun `a name of the player’s own is of no kind`() {
        listOf("Verse 2", "Verse 2, quiet", "Refrén vége", "", "  ").forEach { assertNull(sectionKindOf(it, hungarian)) }
        assertNull(sectionKindOf(null, hungarian))
    }

    @Test
    fun `a section is labelled with its own name before its kind’s`() {
        assertEquals("Verse 2, quiet", sectionLabelOf(SectionKind.VERSE, " Verse 2, quiet ", hungarian))
        assertEquals("Versszak", sectionLabelOf(SectionKind.VERSE, " ", hungarian))
        assertEquals("Mine", sectionLabelOf(null, "Mine", hungarian))
        assertNull(sectionLabelOf(null, null, hungarian))
    }

    @Test
    fun `a kind picked as a label is read back as that kind`() {
        SectionKind.entries.forEach { kind -> assertEquals(kind, sectionKindOf(sectionLabelOf(kind, null, hungarian), hungarian)) }
    }
}
