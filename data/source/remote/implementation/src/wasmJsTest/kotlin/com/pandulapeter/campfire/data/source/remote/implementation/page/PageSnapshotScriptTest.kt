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

import com.pandulapeter.campfire.data.source.remote.implementation.assertTakesTimeInProportion
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * [PAGE_SNAPSHOT_SCRIPT] run over a page laid out by headless Chrome, the only place it can be: what it reads is what
 * is drawn.
 */
class PageSnapshotScriptTest {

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

    /** A chord as such pages set it, each of its name's [parts] in an element of its own (a root, then its quality). */
    private fun chord(vararg parts: String) =
        "<span class=\"anchor\"><span class=\"stack\">" + parts.joinToString("") { "<span class=\"name\">$it</span>" } + "</span></span>"
}

/** Chords raised inline over the syllables they fall on, in a line padded above for them. */
private const val RAISED_STYLE = "<style>.line { display: block; padding-top: 1.2em; } .up { position: relative; top: -1.2em; }</style>"

private fun snapshotTextOf(html: String): String = snapshotTextOf(html, PAGE_SNAPSHOT_SCRIPT)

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
