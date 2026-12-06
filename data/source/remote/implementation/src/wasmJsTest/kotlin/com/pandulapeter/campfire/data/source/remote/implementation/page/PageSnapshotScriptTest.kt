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

    /** A chord as such pages set it, each of its name's [parts] in an element of its own (a root, then its quality). */
    private fun chord(vararg parts: String) =
        "<span class=\"anchor\"><span class=\"stack\">" + parts.joinToString("") { "<span class=\"name\">$it</span>" } + "</span></span>"
}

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
