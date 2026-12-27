/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.print.PrintLabels
import com.pandulapeter.campfire.presentation.ui.print.PrintSong
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.theme.LocalFallbackFontGeneration
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal class LaidOutDocumentProducerTest {

    init {
        registerComposeUiRuntime()
    }

    private val labels = PrintLabels(
        "Key", "Transposition", "Capo", "Tempo", "BPM", "Time", "Missing",
        DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"),
    )

    @Test
    fun `a fallback font that arrives has the pages laid out again before they may be saved`() = runBlocking {
        val text = "{title: Song}\nLa la"
        val source = PrintSource("Song", songs = listOf(PrintSong("song.cho", "Song", "Artist", song = ChordProParser.parse(text), text = text)))
        val settings = PrintSettings(format = PrintSettings.Format.PDF)
        val state = stateOf(source, settings)
        var fonts by mutableIntStateOf(0)
        var laidOut: LaidOutDocument? = null
        var isCurrent = false
        val scene = ImageComposeScene(width = 100, height = 100, coroutineContext = coroutineContext) {
            CompositionLocalProvider(LocalFallbackFontGeneration provides fonts) {
                val newRenderer = rememberPrintRendererFactory()
                val renderer = remember(newRenderer) { newRenderer() }
                val document by produceLaidOutDocument(state, source, settings, labels, renderer, newRenderer, abcRenderer = null)
                laidOut = document
                isCurrent = document?.isLaidOutFrom(source, settings, labels, renderer) == true
            }
        }
        suspend fun renderUntil(condition: () -> Boolean) = withTimeout(20.seconds) {
            do {
                scene.render()
                delay(10.milliseconds)
            } while (!condition())
        }
        try {
            renderUntil { isCurrent }
            val before = laidOut!!.generation

            fonts++
            scene.render()
            scene.render()
            assertFalse(isCurrent)
            renderUntil { isCurrent }

            assertEquals(before + 1, laidOut!!.generation)
            assertFalse(state.layoutFailed)
            assertTrue(laidOut!!.document.pages.isNotEmpty())
        } finally {
            scene.close()
        }
    }

    @Test
    fun `no page is laid out before the songs are analysed`() = runBlocking {
        val text = "{title: Song}\nLa la"
        val analysed = PrintSource("Song", songs = listOf(PrintSong("song.cho", "Song", "Artist", song = ChordProParser.parse(text), text = text)))
        val unanalysed = analysed.copy(songs = analysed.songs.map { it.copy(song = null) }, isAnalysed = false)
        val settings = PrintSettings(format = PrintSettings.Format.PDF)
        val state = stateOf(unanalysed, settings)
        val laidOut = mutableSetOf<PrintSource>()
        val scene = ImageComposeScene(width = 100, height = 100, coroutineContext = coroutineContext) {
            val newRenderer = rememberPrintRendererFactory()
            val renderer = remember(newRenderer) { newRenderer() }
            val document by produceLaidOutDocument(state, state.source, settings, labels, renderer, newRenderer, abcRenderer = null)
            document?.let { laidOut += it.source }
        }
        try {
            repeat(50) {
                scene.render()
                delay(10.milliseconds)
            }
            state.source = analysed
            withTimeout(20.seconds) {
                while (analysed !in laidOut) {
                    scene.render()
                    delay(10.milliseconds)
                }
            }
            assertEquals(setOf(analysed), laidOut)
        } finally {
            scene.close()
        }
    }

    @Test
    fun `frames go on being drawn while a songbook is laid out`() = runBlocking {
        val text = "{title: Song}\n" + (1..40).joinToString("\n\n") { "{sov}\n[C]La la la [G]la la\n[Am]La la la [F]la la\n{eov}" }
        val song = PrintSong("song.cho", "Song", "Artist", song = ChordProParser.parse(text), text = text)
        val source = PrintSource("Songs", songs = List(100) { song })
        val settings = PrintSettings(format = PrintSettings.Format.PDF)
        val state = stateOf(source, settings)
        var isLaidOut = false
        val scene = ImageComposeScene(width = 100, height = 100, coroutineContext = coroutineContext) {
            val newRenderer = rememberPrintRendererFactory()
            val renderer = remember(newRenderer) { newRenderer() }
            val document by produceLaidOutDocument(state, source, settings, labels, renderer, newRenderer, abcRenderer = null)
            isLaidOut = document != null
        }
        try {
            var framesMeanwhile = 0
            withTimeout(60.seconds) {
                while (!isLaidOut) {
                    scene.render()
                    framesMeanwhile++
                    delay(1.milliseconds)
                }
            }

            assertTrue(framesMeanwhile > 3, "Drawn $framesMeanwhile frames")
        } finally {
            scene.close()
        }
    }

    private fun stateOf(source: PrintSource, settings: PrintSettings) = ExportState(
        settings = mutableStateOf(settings),
        pickedFormat = mutableStateOf(null),
        source = mutableStateOf(source),
        failed = mutableStateOf(false),
        attempt = mutableIntStateOf(0),
        page = mutableIntStateOf(0),
        pageView = mutableStateOf(PageView()),
        layoutFailed = mutableStateOf(false),
        leftOut = mutableStateOf(emptySet()),
        player = mutableStateOf(PrintPlayer()),
        analysedPlayer = mutableStateOf(PrintPlayer()),
    )
}
