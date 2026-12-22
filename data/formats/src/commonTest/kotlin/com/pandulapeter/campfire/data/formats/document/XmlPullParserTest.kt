/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class XmlPullParserTest {
    @Test
    fun `many cdata sections in one element parse in linear time`() {
        // Text gathered by copying what came before at every section grows with the square of their number.
        fun xml(sections: Int) = "<a>" + ("<![CDATA[" + "x".repeat(54) + "]]>").repeat(sections) + "</a>"
        assertTakesTimeInProportion(wholeSize = 120_000, inputOf = ::xml) { parseXml(it) }
        assertEquals(120_000 * 54, parseXml(xml(120_000)).text.length)
    }

    @Test
    fun `mixed content concatenates in document order`() {
        val root = parseXml("<a>x<b/>y<![CDATA[z]]></a>")
        assertEquals("xyz", root.text)
        assertEquals("", root.child("b")?.text)
    }

    @Test
    fun `text runs are kept among the children only where asked for`() {
        val xml = "<a>x<b>i</b>y<!-- note --><![CDATA[z]]></a>"
        assertEquals(listOf("#text" to "x", "b" to "i", "#text" to "yz"), parseXml(xml, keepsTextRuns = true).children.map { it.name to it.text })
        assertEquals("xyz", parseXml(xml, keepsTextRuns = true).text)
        assertEquals(listOf("b"), parseXml(xml).children.map { it.name })
    }

    @Test
    fun `a DOCTYPE naming a public DTD is passed over and one after the root is refused`() {
        val doctype = "<!DOCTYPE score-partwise PUBLIC \"-//Recordare//DTD MusicXML 4.0 Partwise//EN\" \"http://www.musicxml.org/dtds/partwise.dtd\">"
        assertEquals("score-partwise", parseXml("<?xml version=\"1.0\"?>\n$doctype\n<score-partwise/>").localName)
        assertFailsWith<IllegalStateException> { parseXml("<a>$doctype</a>") }
    }

    @Test
    fun `XML reader supports entities cdata and alternate prefixes but refuses dtds and deep trees`() {
        val root = parseXml("<x:p xmlns:x='urn:test'><x:t><![CDATA[a<b]]>&amp;&#x151;&#337;&quot;&apos;</x:t></x:p>")
        assertEquals("a<b&\u0151\u0151\"'", root.child("t")?.text)
        assertFailsWith<IllegalStateException> { parseXml("<!DOCTYPE a [<!ENTITY e 'expanded'>]><a>&e;</a>") }
        assertFailsWith<IllegalArgumentException> { parseXml("<a>".repeat(65) + "</a>".repeat(65)) }
        assertFailsWith<IllegalArgumentException> { parseXml("<a><b></a>") }
        assertFailsWith<IllegalArgumentException> { parseXml("</p>\nhello") }
        assertFailsWith<IllegalArgumentException> { parseXml("<a></a></b>") }
        assertFailsWith<IllegalArgumentException> { parseXml("<a>&#x110000;</a>") }
        assertFailsWith<IllegalArgumentException> { parseXml("<a>&external;</a>") }
    }

    @Test
    fun `pathologically many events are still rejected`() {
        assertFailsWith<IllegalArgumentException> { parseXml("<r>" + "<a/>".repeat(350_000) + "</r>") }
    }
}
