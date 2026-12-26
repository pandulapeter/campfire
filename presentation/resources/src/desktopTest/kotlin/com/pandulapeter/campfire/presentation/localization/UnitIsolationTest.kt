/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.localization

import org.w3c.dom.Element
import java.io.File
import java.text.Bidi
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * In a line read from the right, a number and the Latin unit after it are laid out apart: "100 BPM" reads "BPM 100", and
 * its time signature lands between the two, and a sign or a version beside a number changes sides the same way. Only a
 * left-to-right isolate keeps them as they are written.
 */
class UnitIsolationTest {

    @Test
    fun `every number with a Latin unit is isolated in the strings of the languages read from the right`() {
        for (language in listOf("he", "fa")) {
            val texts = elements(language, "string", "item").map { it.textContent }
            assertTrue(texts.any { NUMBER_WITH_UNIT in it }, language)
            assertEquals(emptyList(), texts.filter { NUMBER_WITH_UNIT in ISOLATE.replace(it, "") }, language)
        }
    }

    @Test
    fun `versions, ranges, and least durations are drawn as they are written in the languages read from the right`() {
        for (language in listOf("he", "fa")) {
            val strings = elements(language, "string").associate { it.getAttribute("name") to it.textContent }
            fun assertDrawn(expected: String, key: String, vararg texts: String) {
                val drawn = drawnFromTheRight(strings.getValue(key).withTexts(*texts))
                assertTrue(expected in drawn, "$language, $key: $drawn")
            }
            assertDrawn("Campfire 99.0.0", "app_update_new_version", "99.0.0")
            assertDrawn("Campfire 99.0.0", "app_update_requires_os", "99.0.0", "Windows 11 (26100)")
            assertDrawn("Windows 11 (26100)", "app_update_requires_os", "99.0.0", "Windows 11 (26100)")
            assertDrawn("0 - 9", "songs_unsorted_label")
            assertDrawn("45:00+", "setlists_total_duration_minimum", "45:00")
        }
    }

    private fun elements(language: String, vararg tags: String): List<Element> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/commonMain/composeResources/values-$language/strings.xml"))
        return tags.flatMap { tag -> document.getElementsByTagName(tag).let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } } }
    }

    /** [text] in the order its characters stand on a line of a right-to-left paragraph, from the left, without the isolating marks. */
    private fun drawnFromTheRight(text: String): String {
        val bidi = Bidi(text, Bidi.DIRECTION_RIGHT_TO_LEFT)
        val levels = ByteArray(bidi.runCount) { bidi.getRunLevel(it).toByte() }
        val runs = Array<Any>(bidi.runCount) { run ->
            val written = text.substring(bidi.getRunStart(run), bidi.getRunLimit(run))
            if (levels[run] % 2 == 0) written else written.reversed()
        }
        Bidi.reorderVisually(levels, 0, runs, 0, runs.size)
        return runs.joinToString("").replace(ISOLATING_MARK, "")
    }
}

private val NUMBER_WITH_UNIT = Regex("(\\d|\\$[sd])[  ][A-Za-z]")
private val ISOLATE = Regex("⁦[^⁩]*⁩")
private val ISOLATING_MARK = Regex("[\\u2066-\\u2069]")
