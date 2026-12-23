/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SvgPictureReaderTest {

    private fun read(content: String, attributes: String = "width=\"10\" height=\"10\"") = SvgPictureReader.read("<svg $attributes>$content</svg>")

    private fun shapes(content: String) = assertNotNull(read(content), content).marks.map { it as SvgMark.Shape }

    @Test
    fun `every shape is read as the outline it draws`() {
        assertEquals(
            listOf(
                "M 1.0 2.0 h 3.0 v 4.0 h -3.0 z",
                "M 0.0 5.0 a 5.0 5.0 0 1 0 10.0 0 a 5.0 5.0 0 1 0 -10.0 0 z",
                "M 3.0 6.0 a 2.0 1.0 0 1 0 4.0 0 a 2.0 1.0 0 1 0 -4.0 0 z",
                "M 0.0 0.0 L 9.0 9.0",
                "M 0.0 0.0 L 1.0 1.0 2.0 0.0",
                "M 0.0 0.0 L 1.0 1.0 2.0 0.0 Z",
                "M 1.0 1.0 l 2.0 2.0 z",
            ),
            shapes(
                """<rect x="1" y="2" width="3" height="4"/><circle cx="5" cy="5" r="5"/><ellipse cx="5" cy="6" rx="2" ry="1"/><line x2="9" y2="9"/>""" +
                    """<polyline points="0,0 1,1 2,0"/><polygon points="0 0 1 1 2 0"/><path d="M1 1l2 2z"/>""",
            ).map { it.path },
        )
    }

    @Test
    fun `styles are inherited from the groups around a shape and overruled by its own`() {
        val (first, second) = shapes(
            """<g fill="none" stroke="red" stroke-width="2" opacity="0.5"><path d="M0 0h1"/><path d="M0 0h1" style="stroke:#00F;stroke-width:3px" stroke="green" opacity="0.5"/></g>""",
        )
        assertNull(first.fill)
        assertEquals(SvgInk(0xFF0000, 0.5f) to 2f, first.stroke?.let { it.ink to it.width })
        assertEquals(SvgInk(0x0000FF, 0.25f) to 3f, second.stroke?.let { it.ink to it.width })
    }

    @Test
    fun `a style sheet colors what its simple selectors select`() {
        val inks = shapes(
            """<style>path{fill:red} .a, .b{fill:blue} /* mine */ #c{fill:lime}</style><path d="M0 0h1"/><path class="x a" d="M0 0h1"/><path class="b" id="c" d="M0 0h1"/>""",
        ).map { it.fill?.color }
        assertEquals(listOf<Int?>(0xFF0000, 0x0000FF, 0x00FF00), inks)
        assertNull(read("""<style>g path{fill:red}</style><path d="M0 0h1"/>"""))
    }

    @Test
    fun `black and what names no color are the color of the text`() {
        assertEquals(
            listOf<Int?>(null, null, null, 0xFF0000),
            shapes("""<path d="M0 0h1"/><path d="M0 0h1" fill="#000"/><path d="M0 0h1" fill="currentColor"/><path d="M0 0h1" fill="red"/>""").map { it.fill?.color },
        )
    }

    @Test
    fun `black stays black in a picture that draws anything light`() {
        assertEquals(
            listOf<Int?>(0xFFFFFF, 0x000000, 0x000000),
            shapes("""<rect width="100%" height="100%" fill="white"/><path d="M0 0h1"/><path d="M0 0h1" fill="black"/>""").map { it.fill?.color },
        )
        listOf("""<text font-size="4" fill="white">A</text>""", """<path d="M0 0h1" fill="none" stroke="#FFF"/>""").forEach { light ->
            assertEquals(0x000000, (assertNotNull(read("""<circle r="5"/>$light""")).marks.first() as SvgMark.Shape).fill?.color, light)
        }
    }

    @Test
    fun `a view box is fitted into the size of the picture`() {
        val picture = assertNotNull(read("""<path d="M0 0h1"/>""", """width="40" height="20" viewBox="10 10 10 10""""))
        assertEquals(SvgTransform(a = 2f, d = 2f, x = -10f, y = -20f), picture.marks.single().transform)
        assertEquals(30f to 10f, assertNotNull(read("""<path d="M0 0h1"/>""", """viewBox="0 0 30 10"""")).let { it.width to it.height })
        assertEquals(60f to 20f, assertNotNull(read("""<path d="M0 0h1"/>""", """width="60" viewBox="0 0 30 10"""")).let { it.width to it.height })
        assertEquals(96f, assertNotNull(read("""<path d="M0 0h1"/>""", """width="1in" height="10"""")).width)
    }

    @Test
    fun `a list of transforms is read whole or not at all`() {
        assertEquals(SvgTransform(a = 2f, d = 3f, x = 10f, y = 5f), SvgTransform.parse(" translate (10, 5) ,\nscale(2 3) "))
        assertEquals(SvgTransform(1f, 2f, 3f, 4f, 5f, 6f), SvgTransform.parse("matrix(1 2 3 4 5 6)"))
        assertEquals(SvgTransform.IDENTITY, SvgTransform.parse(""))
        listOf("scale", "scale(", "scale(2", "scale 2)", "scale()", "scale(2)x", "x scale(2)", "Scale(2)", "matrix(1 2)", "scale(scale(2))", "(2)", "2").forEach {
            assertNull(SvgTransform.parse(it), it)
        }
    }

    @Test
    fun `sheet music exported by LilyPond is drawn`() {
        val picture = SvgPictureReader.read(
            """
            <svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" version="1.2" width="210.00mm" height="297.00mm" viewBox="0.0000 -0.0000 119.5016 169.0094">
            <style type="text/css">
            <![CDATA[
            tspan { white-space: pre; }
            ]]>
            </style>
            <line transform="translate(8.5358, 10.0000)" stroke-linejoin="round" stroke-linecap="round" stroke-width="0.1000" stroke="currentColor" x1="0.0500" y1="-0.0000" x2="102.3795" y2="-0.0000"/>
            <a style="color:inherit;" xlink:href="textedit:///song.ly:3:4:5">
            <path transform="translate(14.1286, 9.5000) scale(0.0040, -0.0040)" d="M218 136c55 0 108 -28 108 -89c0 -71 -55 -121 -102 -149z" fill="currentColor"/>
            </a>
            <text transform="translate(50.0000, 5.0000)" font-family="serif" font-weight="bold" font-size="3.0000" text-anchor="start" fill="currentColor"><tspan>
            Song</tspan></text>
            </svg>
            """.trimIndent(),
        )
        assertEquals(3, assertNotNull(picture).marks.size)
    }

    @Test
    fun `a property written out as it is anyway changes nothing`() {
        listOf("writing-mode:lr-tb", "writing-mode:horizontal-tb", "letter-spacing:0em", "word-spacing:0px", "paint-order:markers fill stroke", "marker:none").forEach {
            assertNotNull(read("""<text font-size="4" style="$it"><tspan>Am</tspan></text>"""), it)
        }
        listOf("writing-mode:tb", "letter-spacing:1em", "paint-order:stroke fill markers").forEach { assertNull(read("""<text font-size="4" style="$it">Am</text>"""), it) }
    }

    @Test
    fun `a shared shape is drawn wherever it is used`() {
        val shapes = shapes("""<use href="#a" x="3"/><defs><path id="a" d="M0 0h1"/></defs><g transform="scale(2)"><use xlink:href="#a"/></g>""")
        assertEquals(listOf(SvgTransform(x = 3f), SvgTransform(a = 2f, d = 2f)), shapes.map { it.transform })
        assertNull(read("""<use href="https://example.com/a.svg#a"/><path id="a" d="M0 0h1"/>"""))
    }

    @Test
    fun `words are read with their place and their pieces`() {
        val picture = assertNotNull(read("""<text x="5" y="9" text-anchor="middle" font-size="4"> Hold  <tspan font-weight="bold" dy="1">on</tspan></text>"""))
        val words = picture.marks.single() as SvgMark.Words
        assertEquals(Triple(5f, 9f, SvgAnchor.MIDDLE), Triple(words.x, words.y, words.anchor))
        assertEquals(listOf("Hold " to false, "on" to true), words.runs.map { it.text to it.isBold })
        assertEquals(listOf(0f, 1f), words.runs.map { it.dy })
        assertNull(words.runs.first().ink.color)
    }

    @Test
    fun `a picture with anything that is not drawn is not read at all`() {
        listOf(
            """<image href="https://example.com/a.png" width="5" height="5"/>""",
            """<script>alert(1)</script>""",
            """<foreignObject/>""",
            """<animate attributeName="x"/>""",
            """<path d="M0 0h1"><animate attributeName="d"/></path>""",
            """<linearGradient id="a"/><path d="M0 0h1" fill="url(#a)"/>""",
            """<path d="M0 0h1" filter="url(#a)"/>""",
            """<path d="M0 0h1" style="clip-path:url(#a)"/>""",
            """<g mask="url(#a)"><path d="M0 0h1"/></g>""",
            """<style>@import url(https://example.com/a.css);</style>""",
            """<path d="M0 0h1" transform="tilt(3)"/>""",
            """<path d="hello"/>""",
            """<text x="1 2 3">abc</text>""",
            """<text><textPath href="#a">abc</textPath></text>""",
        ).forEach { assertNull(read("""<path d="M0 0h1"/>$it"""), it) }
        assertNull(read(""))
        assertNull(SvgPictureReader.read("""<svg><path d="M0 0h1"/></svg>"""))
    }

    @Test
    fun `a hostile picture is refused without throwing or growing`() {
        val nested = buildString {
            append("<defs><path id=\"l0\" d=\"M0 0h1\"/>")
            repeat(40) { level -> append("<g id=\"l${level + 1}\">" + "<use href=\"#l$level\"/>".repeat(10) + "</g>") }
            append("</defs><use href=\"#l40\"/>")
        }
        listOf(
            nested,
            """<g id="a"><use href="#a"/></g>""",
            """<g id="a"><use href="#b"/></g><g id="b"><use href="#a"/></g>""",
            """<use id="a" href="#a"/>""",
            "<g>".repeat(50_000),
            "<g>".repeat(50_000) + "</g>".repeat(50_000),
            """<path d="M0 0h1e38"/>""",
            """<path d="M0 0h${"9".repeat(5_000)}"/>""",
            """<rect width="1e30" height="1e30"/>""",
            """<g transform="scale(100000)"><path transform="scale(100000)" d="M0 0h1"/></g>""",
            """<path d="M0 0h1" transform="rotate(NaN)"/>""",
            """<path d="M0 0 a"/>""",
            """<path d="M0 0h1""",
            """<text font-size="1e6">a</text>""",
            """<g font-size="1000000em">""".repeat(8) + """<rect width="1em" height="1"/><rect x="0em" width="1" height="1"/>""" + "</g>".repeat(8),
            """<g font-size="1000%">""".repeat(6) + """<path d="M0 0h1" stroke="red" stroke-width="1em"/>""" + "</g>".repeat(6),
            """<path d="M0 0h1" stroke="red" stroke-width="1000000in"/>""",
            "&".repeat(1_000),
            "<path d=\"M0 0h1\"/>".repeat(6_000),
        ).forEach { assertNull(read(it), it.take(60)) }
        assertNull(read("""<path d="M0 0h1"/>""", """width="1e9" height="10""""))
        assertNull(read("""<path d="M0 0h1"/>""", """width="10" height="10" viewBox="0 0 0 0""""))
        assertNull(read("""<path d="M0 0h1"/>""", """width="-10" height="10""""))
        assertNull(read("""<path d="M0 0h1"/>""", """width="10" height="10" viewBox="0 0 1e-37 1e-37""""))
        assertTrue(shapes("""<path d="M0 0h1" stroke="red" stroke-dasharray="0.0001"/>""").single().stroke!!.dashes.isEmpty())
    }

    @Test
    fun `what is repeated is counted each time it is read`() {
        val uses = """<use href="#a"/>""".repeat(2_400)
        listOf(
            "<defs><text id=\"a\">${"a ".repeat(9_000)}</text></defs>$uses",
            "<defs><text id=\"a\">${"a".repeat(100)}</text></defs>$uses",
            "<defs><text id=\"a\">${"<tspan>a</tspan>".repeat(100)}</text></defs>$uses",
            "<defs><text id=\"a\">${"<tspan/>".repeat(100)}</text><path id=\"b\" d=\"M0 0h1\"/></defs>$uses<use href=\"#b\"/>",
            "<defs><g id=\"a\" style=\"${"fill:red;".repeat(9_000)}\"><path d=\"M0 0h1\"/></g></defs>$uses",
            "<defs><g id=\"a\">${"<title/>".repeat(9_000)}<path d=\"M0 0h1\"/></g></defs>$uses",
            "<defs><symbol id=\"a\" style=\"${"fill:red;".repeat(9_000)}\"><path d=\"M0 0h1\"/></symbol></defs>$uses",
            "<style>path{${"fill:red;".repeat(9_000)}}</style>${"<path d=\"M0 0h1\"/>".repeat(2_400)}",
            "<defs><path id=\"a\" class=\"${"b ".repeat(9_000)}\" d=\"M0 0h1\"/></defs>$uses",
        ).forEachIndexed { index, content -> assertNull(read(content), "Picture $index") }
        assertNotNull(read("""<style>path{fill:red;stroke:blue;stroke-width:0.5}</style>""" + """<path class="b" d="M0 0h1v1h-1z"/>""".repeat(4_000)))
        assertNotNull(read("""<text font-size="4">Hold on</text>""".repeat(500)))
    }

    @Test
    fun `dashes are counted along the whole outline wherever it goes`() {
        fun dashed(path: String) = """<path d="$path" fill="none" stroke="red" stroke-dasharray="0.1"/>"""
        listOf("M0 0h1000000", "M0 0c0 100000 0-100000 1 1", "M0 0a9000 9000 0 1 0 1 0", "M0 0q0 9000 1 0t1 0 1 0 1 0").forEach { assertNull(read(dashed(it)), it) }
        assertNull(read("""<g transform="scale(1000 0.001)">${dashed("M0 0v1000000")}</g>"""))
        assertNull(read(dashed("M0 0h10").repeat(1_100)))
        assertNotNull(read(dashed("M0 0h10").repeat(900)))
        assertTrue(assertNotNull(read(dashed("M0 0h1000"))).textLength >= 5_000)
        assertNotNull(read("""<circle cx="5" cy="5" r="4" fill="none" stroke="red" stroke-dasharray="1 0.5"/>"""))
    }

    @Test
    fun `reading takes time in proportion to the picture`() {
        fun text(count: Int) = """<svg width="9" height="9"><style>.a{fill:red}</style>""" + """<path class="a" d="M0 0h1v1z"/>""".repeat(count) + "</svg>"
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::text) { SvgPictureReader.read(it) }
        assertTakesTimeInProportion(wholeSize = 60_000, inputOf = { "M0 0" + "h1v1".repeat(it) }) { SvgPathData.normalized(it) }
        listOf("scale(", "scale(1", "scale", "scale(1)", "rotate(1 ").forEach { piece ->
            assertTakesTimeInProportion(wholeSize = 16_000, inputOf = piece::repeat) { SvgTransform.parse(it) }
        }
    }
}
