/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.data.source.remote.implementation.page

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [PAGE_SNAPSHOT_SCRIPT] run over a page laid out by headless Chrome, the only place it can be: what it reads is what
 * is drawn.
 */
class PageSnapshotScriptTest {

    @Test
    fun `the songs a page states for search engines are read wherever its data holds them`() {
        fun data(json: String) = "<script type=\"application/ld+json\">$json</script>"
        val songs = songsOf(
            data("{ not json") +
                data("""{"@graph":[{"@type":"WebPage","name":"Songbook"},{"@type":["CreativeWork","MusicComposition"],"name":"Lantern &amp;amp; Hill","composer":[{"name":"Dana Levi"},{"name":"Noa Bar"}],"recordedAs":{"@type":"MusicRecording","byArtist":{"name":"The Invented Band"}}}]}""") +
                data("[{\"@type\":\"http://schema.org/SheetMusic\",\"name\":\"River\nlight\"},{\"@type\":\"MusicGroup\",\"name\":\"The Invented Band\"}]") +
                "<p>Am</p>",
        )

        assertEquals("Lantern & Hill / The Invented Band | River light / ", songs)
        assertEquals("", songsOf("<p>Am</p>"))
    }

    @Test
    fun `a page’s own song is read behind the many it links to and neither the site nor a broken name is its artist`() {
        fun data(json: String) = "<script type=\"application/ld+json\">$json</script><p>Am</p>"
        val links = (1..20).joinToString(",") { """{"@type":"MusicRecording","name":"Link $it"}""" }
        assertTrue(songsOf(data("""[$links,{"@type":"MusicRecording","name":"Lantern Hill"}]""")).endsWith("Lantern Hill / "))
        val site = """{"@type":"Organization","name":"Songbook"}"""
        assertEquals("Lantern Hill / ", songsOf(data("""{"@type":"MusicComposition","name":"Lantern Hill","author":$site}""")))
        assertEquals("Lantern Hill / Dana Levi", songsOf(data("""{"@type":"MusicComposition","name":"Lantern Hill","author":[$site,{"@type":["Thing","Person"],"name":"Dana Levi"}]}""")))
        assertEquals("Lantern Hill / Dana Levi", songsOf(data("""{"@type":"MusicComposition","name":"Lantern Hill","author":$site,"composer":"Dana Levi"}""")))
        assertEquals("Lantern Hill / ", songsOf(data("""{"@type":"MusicRecording","name":"Lantern Hill","byArtist":"Ren&eacute;e"}""")))
    }

    @Test
    fun `a chord in a box lifted over a zero-width anchor inside a word is written whole in a chord row over its syllable`() {
        val text = snapshotTextOf(
            """
            <style>
                .line { display: block; padding-top: 1.2em; }
                .anchor { display: inline-block; position: relative; width: 0; height: 1em; vertical-align: baseline; }
                .stack { position: absolute; bottom: 100%; left: 0; white-space: nowrap; line-height: 1.2; }
            </style>
            <div>
                <span class="line">${chord("D")}ஆச்சர்யமே! அதி${chord("G")}சயமே</span>
                <span class="line">यीशु मसी${chord("E", "m")}ह तेरा ${chord("A")}नाम</span>
            </div>
            """.trimIndent(),
        )

        assertTrue("D           G\nஆச்சர்யமே! அதிசயமே\n" in text, text)
        assertTrue("       Em    A\nयीशु मसीह तेरा नाम" in text, text)
    }

    @Test
    fun `a chord row over its lyric in a preformatted block stays as it is`() {
        val text = snapshotTextOf(
            "<pre><span class=\"chord\">G</span>       <span class=\"chord\">Em</span>\nWhen the night has come\n" +
                "<span class=\"chord\">C</span>         <span class=\"chord\">D</span>\nAnd the land is dark</pre>",
        )

        assertTrue("G       Em\nWhen the night has come\nC         D\nAnd the land is dark" in text, text)
    }

    @Test
    fun `chords drawn apart in boxes of their own over no lyric are written as a chord row`() {
        val text = snapshotTextOf(
            """
            <style>
                .intro .chord, .index a { display: inline-block; margin-right: 1em; }
            </style>
            <div class="intro"><span class="chord">C</span><span class="chord">Am</span><span class="chord"><b>G</b><i>7</i></span></div>
            <div>Hello world</div>
            <div class="index"><a>A</a><a>B</a><a>C</a><a>D</a><a>E</a><a>F</a><a>G</a><a>H</a><a>I</a><a>J</a></div>
            """.trimIndent(),
        )

        assertTrue("C Am G7\nHello world" in text, text)
        // A row of links one letter each is no row of chords, though its first ones are chords' names.
        assertTrue("\nABCDEFGHIJ" in text, text)
    }

    @Test
    fun `chords glued into the words of their line and told from them by their color alone are written in a chord row over it`() {
        val text = snapshotTextOf(
            """
            <style>.chord { color: red; }</style>
            <pre>Intro: <span class="chord"><a>D</a> <a>A</a></span>

            <span class="chord"><a>D</a></span>Százéves <span class="chord"><a>A</a></span>kút, magas<span class="chord"> <a>Hm</a></span>fák
            <span class="chord"><a>G</a></span>Nézd amit <span class="chord">[F#7]</span>látsz</pre>
            <div><span class="chord">C</span>Tiszta vi<span class="chord">G</span>zé</div>
            <p><b>A</b>lma és <b>E</b>gy</p>
            """.trimIndent(),
        )

        assertTrue("Intro: D A\n" in text, text)
        assertTrue("D        A          Hm\nSzázéves kút, magas fák\nG         F#7\nNézd amit látsz" in text, text)
        assertTrue("C        G\nTiszta vizé" in text, text)
        // A letter set apart in the word's own color is no chord.
        assertTrue("\nAlma és Egy" in text, text)
    }

    @Test
    fun `colored chords in brackets alone and a colored letter a raised chord is sung on stay in their words`() {
        val text = snapshotTextOf(
            """
            $RAISED_STYLE
            <style>.chord { color: red; } u { color: blue; }</style>
            <p>Am<span class="chord">[G]</span>azing grace, how <span class="chord">[C]</span>sweet the <span class="chord">[G]</span>sound</p>
            <div><span class="line">Il navi<span class="up">G</span><u>D</u>uait en <span class="up">C</span><u>E</u>re</span></div>
            <p><span class="chord">Ré</span><u>D</u>es bateaux</p>
            """.trimIndent(),
        )

        // Brackets alone are ChordPro, which the import reads as it is.
        assertTrue("Am[G]azing grace, how [C]sweet the [G]sound" in text, text)
        assertTrue("       G        C\nIl naviDuait en Ere" in text, text)
        assertTrue("\nRéDes bateaux" in text, text)
    }

    @Test
    fun `a stacked chord row read from the right counts its columns by grapheme clusters`() {
        // The joiner after the second letter is no column of its own, as the chord sheet's reading counts it.
        val word = "\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645"
        val text = snapshotTextOf(
            """
            <style>
                .run { display: flex; flex-wrap: wrap; }
                .chunk { display: flex; flex-direction: column; align-items: flex-start; margin-left: 0.4em; }
                .name { direction: ltr; }
            </style>
            <div class="run" dir="rtl">
                <div class="chunk"><span class="name">Am</span><span>$word</span></div>
                <div class="chunk"><span class="name">G</span><span>تو</span></div>
                <div class="chunk"><span class="name">C</span><span>را</span></div>
            </div>
            <p dir="rtl">$word</p>
            """.trimIndent(),
        )

        assertTrue("  C  G      Am\n$word \u062A\u0648 \u0631\u0627 " in text, text)
    }

    @Test
    fun `Thai sara am takes a column of a chord row raised over its lyric`() {
        // No chord over the sara am's syllable: one there would push the next to the same column by the gap between chords.
        val (water, eye, flow) = listOf("\u0E19\u0E49\u0E33", "\u0E15\u0E32", "\u0E44\u0E2B\u0E25")
        val text = snapshotTextOf(
            """
            <style>
                .line { display: block; padding-top: 1.2em; }
                .up { position: relative; top: -1.2em; }
            </style>
            <div><span class="line">$water<span class="up">G</span>$eye<span class="up">Am</span>$flow</span></div>
            """.trimIndent(),
        )

        assertTrue(text.lines().any { it.trimEnd() == "  G Am" }, text)
    }

    @Test
    fun `a chord raised between a consonant and its vowel sign leaves the next chords at the columns of the whole line`() {
        val (consonant, rest, home, you) = listOf("\u0915", "\u0941\u0932\u0928\u093E", "\u0918\u0930", "\u0924\u0941\u092E")
        val text = snapshotTextOf(
            """
            $RAISED_STYLE
            <div><span class="line"><span class="up">C</span>$consonant<span class="up">G</span>$rest <span class="up">D</span>$home <span class="up">Am</span>$you</span></div>
            """.trimIndent(),
        )

        // A sum of each part's columns would count the vowel sign after G as a mark of its own, a column, moving D and Am right.
        assertTrue("C G  D  Am\n$consonant$rest $home $you" in text, text)
    }

    @Test
    fun `a page whose library replaces the builtins is read on the browser’s own and gets its library’s back`() {
        val read = readWithReplacedBuiltinsOf(
            "$RAISED_STYLE<div aria-modal=\"true\">Accept cookies</div><div><span class=\"line\"><span class=\"up\">C</span>la la " +
                "<span class=\"up\">G</span>la</span></div>" + "<div>Hello world, a page long enough for the modal to be hidden</div>",
        )

        assertTrue("C     G\nla la la\nHello world, a page long enough for the modal to be hidden" in read, read)
        assertTrue("Accept cookies" !in read, read)
    }

    @Test
    fun `a grid of one character a box whose chords stand only over their letters is read as chord rows over the lyric`() {
        val text = snapshotTextOf(
            """
            <style>
                .grid-line { display: flex; }
                .cell { display: flex; position: relative; height: 50px; line-height: 50px; }
                .cell b { display: block; font-weight: normal; }
                .cell.gap { width: 0.6em; }
                .cell i { position: absolute; top: 0; display: flex; height: 20px; line-height: 20px; font-style: normal; }
                .cell i span { display: block; }
                .cell u { display: none; }
            </style>
            <div>
                <div class="grid-line">${gridCells("Na hladinu", mapOf(0 to "G", 3 to "Emi"))}</div>
                <div class="grid-line">${gridCells("a kolem", mapOf(0 to "Ami", 2 to "C"))}</div>
            </div>
            """.trimIndent(),
        )

        assertTrue("G  Emi\nNa hladinu\nAmi C\na kolem" in text, text)
    }

    @Test
    fun `a chord whose name is set in flex items of its own over its chunk is written whole in a chord row`() {
        val text = snapshotTextOf(
            """
            <style>
                .song-line { line-height: 24px; }
                .song-line .c, .song-line .t, .song-line .tag { display: inline-block; }
                .song-line .s { display: flex; }
                .song-line .s span { display: block; }
                .song-line .t { height: 24px; }
                .song-line .tag { margin-left: -2em; }
            </style>
            <div style="padding-left: 3em"><div class="song-line"><span> </span><span class="tag">1.&nbsp;</span>${signed("D", "Pán&nbsp;")}${signed("A7", "zastavil se&nbsp;")}<span class="c"><span class="s"></span><span class="t">na&nbsp;</span></span>${signed("D7", "")}</div></div>
            """.trimIndent(),
        )

        // The verse's label is drawn to the left of the blank the line starts with, and D7 stands over no chunk.
        assertTrue("   D   A7             D7\n1. Pán zastavil se na" in text, text)
    }

    @Test
    fun `a row of notes in boxes of their own is no chord set in pieces`() {
        val text = snapshotTextOf(
            """
            <style>.notes { display: flex; } .notes span { display: block; width: 1.5em; }</style>
            <div class="notes"><span>A</span><span>C</span><span>E</span><span>A</span></div>
            """.trimIndent(),
        )

        // A chord diagram's strings, each a note's name, read one by one.
        assertFalse("ACEA" in text, text)
    }

    @Test
    fun `Czech minor chords and chords raised between spaced words are written in a chord row over their words`() {
        val text = snapshotTextOf(
            """
            <style>.akord { color: rgb(184, 48, 0); vertical-align: super; } sup.c { color: blue; display: inline-block; }</style>
            <pre>1. <span class="akord">C</span>Slunce je zlatou skobou <span class="akord">Ami</span>na vobloze</pre>
            <p>V doli <sup class="c">A<span class="tip"></span></sup> nách – kvitne  <sup class="c">E</sup> kvet<br>jeho  <sup class="c">C#mi</sup> jas</p>
            <p>znova a  <sup class="c">G#mi7</sup>  <sup class="c">H</sup> rád</p>
            <div><span style="color: red"><span>&nbsp;&nbsp;&nbsp; </span>Am</span></div><div>A kutyákat elengedtem,</div>
            <div><strong>&nbsp;&nbsp;&nbsp;&nbsp; G<br></strong>Über die Brücken</div>
            """.trimIndent(),
        )

        assertTrue("   C                       Ami\n1. Slunce je zlatou skobou na vobloze" in text, text)
        // A chord set into a word with a space each side leaves the word as the page splits it, with one space.
        assertTrue("       A             E\nV doli nách – kvitne kvet\n     C#mi\njeho jas" in text, text)
        // Two chords over one gap.
        assertTrue("        G#mi7 H\nznova a rád" in text, text)
        // A chord row whose spaces are set in an element of their own, or whose line break is inside the chord's, keeps them.
        assertTrue("\u00A0\u00A0\u00A0 Am\nA kutyákat elengedtem,\n\u00A0\u00A0\u00A0\u00A0 G\nÜber die Brücken" in text, text)
    }

    @Test
    fun `chords a page draws as raised generated content over their letters are written in a chord row`() {
        val text = snapshotTextOf(
            """
            <style>
                .ch::before { content: attr(data-chord); position: relative; top: -1.2em; display: inline-block; }
                p.sheet { line-height: 2.4; }
                .icon::before { content: "C"; }
            </style>
            <p class="sheet">Hier en<span class="ch" data-chord="Em7">c</span>ore j'avais vingt <span class="ch" data-chord="A7(STOP)">a</span>ns</p>
            <p><span class="icon">x</span>Home</p>
            """.trimIndent(),
        )

        assertTrue("       Em7                A7\nHier encore j'avais vingt ans" in text, text)
        // Generated content not raised over its line is no chord.
        assertTrue("\nxHome" in text, text)
    }

    @Test
    fun `a lifted chord followed by a count in an element of its own is written alone over the word it is set in`() {
        val text = snapshotTextOf(
            """
            <style>
                .anchor { position: relative; display: inline-block; }
                .lift { position: absolute; bottom: 100%; left: 0; white-space: nowrap; }
                .pill { display: inline-flex; }
                .pill b { display: block; }
                .verse { padding-top: 1.5em; }
            </style>
            <div class="verse" dir="rtl"><span class="anchor"><span>היית</span></span><span> </span><span class="anchor"><span>של</span></span><span> </span><span class="anchor"><span>ה</span></span><span class="anchor"><span class="lift"><span class="pill">Am<b>×2</b></span></span><span>כל</span></span></div>
            <div class="verse" dir="rtl"><span class="anchor"><span>גוף</span></span><span> </span><span class="anchor"><span class="lift"><span class="pill">G<b>×2</b></span></span><span>שלא</span></span></div>
            """.trimIndent(),
        )

        assertTrue("         Am\nהיית של הכל\n    G\nגוף שלא" in text, text)
    }

    @Test
    fun `a wording for screen readers beside the drawn text it stands for is left out - one alone is read`() {
        val text = snapshotTextOf(
            """
            <style>.spoken { position: absolute; width: 1px; height: 1px; overflow: hidden; white-space: nowrap; }</style>
            <h1 class="spoken">The title</h1>
            <div dir="rtl" style="white-space: pre"><span class="spoken">آکوردها: Am، F، Am</span><span aria-hidden="true"><strong>Am</strong>      <strong>F</strong>      <strong>Am</strong></span></div>
            <div dir="rtl">تو هر شب واسه من</div>
            """.trimIndent(),
        )

        assertTrue("The title" in text, text)
        assertTrue("Am      F      Am\nتو هر شب واسه من" in text, text)
        assertFalse("آکوردها" in text, text)
    }

    @Test
    fun `a right-to-left sheet in a proportional font has each chord over the letter drawn under its right edge`() {
        val text = snapshotTextOf(
            """
            $PROPORTIONAL_STYLE
            <div dir="rtl">
                <div class="row" dir="ltr">${drawnChords("C" to "עולם", "Am" to "שלום")}</div>
                <div class="row" dir="ltr">שלום עולם יפה</div>
            </div>
            """.trimIndent(),
        )

        assertTrue("     C   Am\nשלום עולם יפה" in text, text)
    }

    @Test
    fun `chords drawn past the end of a right-to-left lyric in a proportional block stay after it in their order`() {
        val text = snapshotTextOf(
            "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\">${drawnChords("D" to "עולם", "G" to "שלום עולם")}Am\nשלום\n" +
                "${drawnChords("C" to "עולם", "Em" to "ילדה")}\nילדה עולם טובה</pre></div>",
        )

        assertTrue("D G    Am\nשלום\n     C   Em\nילדה עולם טובה" in text, text)
    }

    @Test
    fun `a right-to-left sheet typed in a monospace font and a chord row over no lyric keep their spaces`() {
        val monospace = snapshotTextOf(
            "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\" style=\"font-family: monospace\">C      Am  \nשלום עולם יפה</pre></div>",
        )
        val alone = snapshotTextOf(
            "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\">C      Am  \n\nשלום עולם יפה</pre></div>",
        )

        assertTrue("  C      Am\nשלום עולם יפה" in monospace, monospace)
        assertTrue("  C      Am\n\nשלום עולם יפה" in alone, alone)
    }

    @Test
    fun `a right-to-left sheet’s chord row ending in a sharp keeps it on its chord`() {
        val proportional = snapshotTextOf(
            "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\">${drawnChords("C" to "עולם", "F#" to "שלום")}\nשלום עולם יפה</pre></div>",
        )
        val monospace = snapshotTextOf(
            "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\" style=\"font-family: monospace\">C      F#  \nשלום עולם יפה</pre></div>",
        )
        val tabbed = snapshotTextOf(
            "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\">F#\t \n\nשלום עולם יפה</pre></div>",
        )

        assertTrue("     C   F#\nשלום עולם יפה" in proportional, proportional)
        assertTrue("  C      F#\nשלום עולם יפה" in monospace, monospace)
        assertTrue(" \tF#\n\nשלום עולם יפה" in tabbed, tabbed)
    }

    @Test
    fun `a right-to-left lyric drawing a tick at each chord change has its chords set on the letters after the ticks`() {
        // The ticks take no room, so that a chord stands over the same place of the lyric with and without them in any font.
        fun page(lyric: String) = "$PROPORTIONAL_STYLE<style>.tick::after { content: ''; border-right: 1px solid; margin-right: -1px; }</style>" +
            "<div dir=\"rtl\"><div class=\"row\" dir=\"ltr\">Am   C</div><div class=\"row\" dir=\"ltr\">$lyric</div></div>"
        val ticked = snapshotTextOf(page("<span class=\"tick\"></span>שלום עולם י<span class=\"tick\"></span>פה"))
        val miscounted = snapshotTextOf(page("<span class=\"tick\"></span>שלום עולם י<span class=\"tick\"></span>פ<span class=\"tick\"></span>ה"))
        val unticked = snapshotTextOf(page("שלום עולם יפה"))

        assertTrue("Am          C\nשלום עולם יפה" in ticked, ticked)
        assertFalse("Am          C\n" in unticked, unticked)
        assertEquals(unticked, miscounted)
    }

    @Test
    fun `a line is marked with the direction of its block whatever its letters and however its chords are boxed`() {
        val page = "<style>.box { display: inline-block; direction: ltr; }</style>"

        assertEquals("0 0 0", directionsOf("<pre>Lantern song\nAm      C\nשלום עולם יפה</pre>"))
        assertEquals("1 1", directionsOf("<div dir=\"rtl\"><pre>Am      C\nשלום עולם יפה</pre></div>"))
        assertEquals("1 1", directionsOf("<div dir=\"rtl\"><pre>Am      C\nLanterns on the hill</pre></div>"))
        // A left-to-right word inside the line is no line, nor are the boxes a row's chords are set in.
        assertEquals("1 1", directionsOf("$page<div dir=\"rtl\"><div><i class=\"box\">Am</i> <i class=\"box\">C</i></div><div>שלום <span dir=\"ltr\">Hello</span></div></div>"))
        // A whole sheet in such a box is laid out in it.
        assertEquals("0 0", directionsOf("$page<div dir=\"rtl\"><div class=\"box\">Am C<br>Lanterns on the hill</div></div>"))
    }

    @Test
    fun `a line that does not line up on the edge its direction starts from is marked with none`() {
        assertEquals("-", directionsOf("<div style=\"text-align: right\">שלום עולם יפה</div>"))
        assertEquals("-", directionsOf("<div align=\"right\">שלום עולם יפה</div>"))
        assertEquals("-", directionsOf("<div dir=\"rtl\" style=\"text-align: left\">Lanterns on the hill</div>"))
        assertEquals("- -", directionsOf("<div align=\"center\">Am   C<br>Lanterns on the hill</div>"))
        assertEquals("- -", directionsOf("<pre dir=\"auto\">Am   C\nשלום עולם יפה</pre>"))
        assertEquals("- -", directionsOf("<p dir=\"auto\">Am C</p><p dir=\"auto\">שלום <b>עולם</b> יפה</p>"))
        assertEquals("0 1", directionsOf("<div style=\"text-align: left\">Lanterns on the hill</div><div dir=\"rtl\" style=\"text-align: right\">שלום עולם יפה</div>"))
    }

    @Test
    fun `a sheet set flush right from the left is marked as read from the right whether or not its text changes`() {
        val changed = "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\" style=\"font-family: monospace\">C      Am  \nשלום עולם יפה</pre></div>"
        val unchanged = "$PROPORTIONAL_STYLE<div dir=\"rtl\"><pre class=\"row\" dir=\"ltr\" style=\"font-family: monospace\">C      Am\nשלום עולם יפה</pre></div>"

        assertTrue("  C      Am\nשלום עולם יפה" in snapshotTextOf(changed), snapshotTextOf(changed))
        assertEquals("1 1", directionsOf(changed))
        assertTrue("\nC      Am\nשלום עולם יפה" in "\n" + snapshotTextOf(unchanged).trim(), snapshotTextOf(unchanged))
        assertEquals("1 1", directionsOf(unchanged))
    }

    @Test
    fun `a line whose raised chords the script writes over its words is marked only where they are read from the left`() {
        fun page(words: String) = "$RAISED_STYLE<div dir=\"rtl\"><span class=\"line\"><span class=\"up\">C</span>$words <span class=\"up\">G</span>$words</span></div>"

        assertEquals("0 0", directionsOf(page("lantern")))
        assertEquals("- -", directionsOf(page("שלום")))
    }

    @Test
    fun `a line of many raised chords is read in time in proportion to their number`() {
        // Chords raised inline over their syllables, as Polish and Czech songbooks set them: the columns and the glued-chord loop.
        fun page(chords: Int) = "$RAISED_STYLE<div><span class=\"line\">" + (0 until chords).joinToString("") { "<span class=\"up\">C</span>la " } + "</span></div>"
        assertTrue("C  C  C\nla la la" in snapshotTextOf(page(3)), snapshotTextOf(page(3)))
        assertTakesTimeInProportion(wholeSize = 2_048, inputOf = ::page) { snapshotTextOf(it) }
    }

    @Test
    fun `a long row of chords set in two elements each is read in time in proportion to their number`() {
        // The third test’s boxes drawn apart, each name in two elements: wholeChord’s walk and isChordRun.
        fun page(chords: Int) = "<style>.intro .chord { display: inline-block; margin-right: 1em; }</style><div class=\"intro\">" +
            (0 until chords).joinToString("") { "<span class=\"chord\"><b>G</b><i>7</i></span>" } + "</div><div>Hello world</div>"
        assertTakesTimeInProportion(wholeSize = 2_048, inputOf = ::page) { snapshotTextOf(it) }
    }

    /**
     * Each letter of a [lyric] in a box of its own, a chord of [chords] (its root and quality apart, its fingering hidden)
     * over the letter at its index.
     */
    private fun gridCells(lyric: String, chords: Map<Int, String>) = lyric.mapIndexed { index, letter ->
        val chord = chords[index]?.let { "<i><span>${it.take(1)}</span><span>${it.drop(1)}</span></i><u>2.</u>" }.orEmpty()
        if (letter == ' ') "<span class=\"cell gap\"><b> </b></span>" else "<span class=\"cell\"><b>$letter</b>$chord</span>"
    }.joinToString("")

    /**
     * A chord row from its left end, each chord's right edge drawn as far from the next one's (the last one's from the row's
     * end) as its words and a space are wide in whatever font the browser has.
     */
    private fun drawnChords(vararg chords: Pair<String, String>) =
        chords.joinToString("") { (name, words) -> "<b class=\"name\"><bdi dir=\"ltr\">$name</bdi></b> <i class=\"gap\" data-words=\"$words\"></i>" }

    /** A chord over its [chunk], its name's root and quality set in flex items of their own beside invisible marks. */
    private fun signed(name: String, chunk: String) =
        "<span class=\"c\"><span class=\"s\"><span>&#8203;</span><span>${name.take(1)}</span><span>${name.drop(1)}</span><span> </span></span>" +
            "<span class=\"t\">$chunk</span></span>"

    /** A chord as such pages set it, each of its name's [parts] in an element of its own (a root, then its quality). */
    private fun chord(vararg parts: String) =
        "<span class=\"anchor\"><span class=\"stack\">" + parts.joinToString("") { "<span class=\"name\">$it</span>" } + "</span></span>"
}

/** Chords raised inline over the syllables they fall on, in a line padded above for them. */
private const val RAISED_STYLE = "<style>.line { display: block; padding-top: 1.2em; } .up { position: relative; top: -1.2em; }</style>"

/** Rows set flush right as their lyric is, each chord taking no room of its own and ending where it stands. */
private const val PROPORTIONAL_STYLE = "<style>.row { white-space: pre; text-align: right; font: 16px sans-serif; margin: 0; } " +
    ".name { display: inline-block; width: 0; direction: rtl; font-weight: normal; } .gap { display: inline-block; font-style: normal; } .gap::after { content: attr(data-words); }</style>"

private fun snapshotTextOf(html: String): String = snapshotTextOf(html, PAGE_SNAPSHOT_SCRIPT)

/** The `rtl` mark of each printed line of [html], a `-` for one with none, whatever else the page around it prints. */
private fun directionsOf(html: String): String = directionsOf(html, PAGE_SNAPSHOT_SCRIPT)

/** The songs [html] states, `title / artist` each. */
private fun songsOf(html: String): String = songsOf(html, PAGE_SNAPSHOT_SCRIPT)

private fun readWithReplacedBuiltinsOf(html: String): String = readWithReplacedBuiltinsOf(html, PAGE_SNAPSHOT_SCRIPT)

private fun snapshotTextOf(html: String, script: String): String = js(
    """(() => {
        const holder = document.createElement('div');
        holder.innerHTML = html;
        document.body.appendChild(holder);
        try {
            return JSON.parse(eval(script)).text;
        } finally {
            holder.remove();
        }
    })()"""
)

private fun songsOf(html: String, script: String): String = js(
    """(() => {
        const holder = document.createElement('div');
        holder.innerHTML = html;
        document.body.appendChild(holder);
        try {
            return JSON.parse(eval(script)).songs.map((song) => song.title + ' / ' + song.artist).join(' | ');
        } finally {
            holder.remove();
        }
    })()"""
)

private fun directionsOf(html: String, script: String): String = js(
    """(() => {
        const holder = document.createElement('div');
        holder.innerHTML = '<div>first of it</div>' + html + '<div>last of it</div>';
        document.body.appendChild(holder);
        try {
            const snapshot = JSON.parse(eval(script));
            const lines = snapshot.text.split('\n').map((line) => line.trim());
            const first = lines.indexOf('first of it');
            const last = lines.indexOf('last of it');
            if (first < 0 || last < first) return 'not read: ' + snapshot.text;
            return snapshot.marks.filter((mark, index) => index > first && index < last && lines[index]).map((mark) => (mark.rtl === undefined ? '-' : mark.rtl)).join(' ');
        } finally {
            holder.remove();
        }
    })()"""
)

/**
 * The snapshot's text, read on a page whose library replaces builtins as Prototype.js does (a `filter` that throws on a
 * `NodeList`, an `Array.from` that reads a `Set` as empty, a `reduce` that does not reduce, a `toJSON` that has
 * `JSON.stringify` encode an array as a text, and an element's `remove` that throws), or what went wrong: its marks not a
 * list, or the library's builtins not back after.
 */
private fun readWithReplacedBuiltinsOf(html: String, script: String): String = js(
    """(() => {
        const holder = document.createElement('div');
        holder.innerHTML = html;
        document.body.appendChild(holder);
        const library = {
            filter: function (keep) { const kept = []; this.each((value) => { if (keep(value)) kept.push(value); }); return kept; },
            from: function (iterable) { const length = (iterable && iterable.length) || 0; const all = []; for (let i = 0; i < length; i++) all.push(iterable[i]); return all; },
            reduce: function () { return this.length > 1 ? this : this[0]; },
            toJSON: function () { return 'a text'; },
            remove: function () { throw new TypeError('not this way'); },
        };
        const before = {filter: Array.prototype.filter, from: Array.from, reduce: Array.prototype.reduce, remove: Element.prototype.remove};
        Array.prototype.filter = library.filter;
        Array.from = library.from;
        Array.prototype.reduce = library.reduce;
        Array.prototype.toJSON = library.toJSON;
        Element.prototype.remove = library.remove;
        try {
            const snapshot = JSON.parse(eval(script));
            if (!Array.isArray(snapshot.marks)) return 'marks: ' + JSON.stringify(snapshot.marks);
            if (Array.prototype.filter !== library.filter || Array.from !== library.from || Array.prototype.reduce !== library.reduce || Array.prototype.toJSON !== library.toJSON) return 'not put back';
            return snapshot.text.trim();
        } finally {
            Array.prototype.filter = before.filter;
            Array.from = before.from;
            Array.prototype.reduce = before.reduce;
            delete Array.prototype.toJSON;
            Element.prototype.remove = before.remove;
            holder.remove();
        }
    })()"""
)
