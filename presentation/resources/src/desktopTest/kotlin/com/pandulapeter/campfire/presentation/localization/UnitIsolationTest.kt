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
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * In a line read from the right, a number and the Latin unit after it are laid out apart: "100 BPM" reads "BPM 100", and
 * its time signature lands between the two. Only a left-to-right isolate keeps them as they are written.
 */
class UnitIsolationTest {

    @Test
    fun `every number with a Latin unit is isolated in the strings of the languages read from the right`() {
        for (language in listOf("he", "fa")) {
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/commonMain/composeResources/values-$language/strings.xml"))
            val texts = listOf("string", "item").flatMap { tag ->
                document.getElementsByTagName(tag).let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }
            }.map { it.textContent }
            assertTrue(texts.any { NUMBER_WITH_UNIT in it }, language)
            assertEquals(emptyList(), texts.filter { NUMBER_WITH_UNIT in ISOLATE.replace(it, "") }, language)
        }
    }
}

private val NUMBER_WITH_UNIT = Regex("(\\d|\\$[sd])[  ][A-Za-z]")
private val ISOLATE = Regex("⁦[^⁩]*⁩")
