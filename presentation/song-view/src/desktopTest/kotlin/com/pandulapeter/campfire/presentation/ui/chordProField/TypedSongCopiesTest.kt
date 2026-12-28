/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.platformTypefacesLoader
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.skia.paragraph.FontCollection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Typing into the field leaves no laid out copy of the whole song behind for each letter: the texts Skia keeps, 128 of
 * them whatever their length, stay as many however many letters are typed.
 */
internal class TypedSongCopiesTest {

    init {
        registerComposeUiRuntime()
    }

    @Test
    fun `the texts kept laid out do not grow in number with the letters typed`() {
        val state = TextFieldState(SONG, TextRange(SONG.indexOf(TYPED_AFTER) + TYPED_AFTER.length))
        val text = derivedStateOf { state.text.toString() }
        lateinit var resolver: FontFamily.Resolver
        val scene = ImageComposeScene(width = 800, height = 600) {
            resolver = LocalFontFamilyResolver.current
            ChordProTextField(
                modifier = Modifier.fillMaxSize(),
                textFieldState = state,
                text = text,
                textDirection = mutableStateOf(WritingDirection.LEFT_TO_RIGHT),
                isCompactTyping = false,
                scrollState = ScrollState(0),
                horizontalScrollState = ScrollState(0),
                contentPadding = PaddingValues(),
                searchHighlights = { null },
                problems = { null },
                searchSheetTop = { null },
                selectionReveals = emptyFlow(),
            )
        }
        try {
            var frame = 0L
            fun typeLetter() {
                state.edit { replace(selection.min, selection.max, "a") }
                scene.render(nanoTime = frame++ * FRAME_NANOS).close()
            }
            typeLetter()
            val keptAtFirst = resolver.keptTexts()
            repeat(LETTERS) { typeLetter() }
            val kept = resolver.keptTexts() - keptAtFirst
            assertTrue(kept < LETTERS / 4, "$LETTERS letters left $kept more texts laid out.")

            // The cache is only passed over by the field's lines: the texts of the rest of the app are still kept.
            val keptBefore = resolver.keptTexts()
            TextMeasurer(resolver, LocaleList("en"), Density(1f), LayoutDirection.Ltr).measure("A text of another part of the app")
            assertEquals(keptBefore + 1, resolver.keptTexts())
        } finally {
            scene.close()
        }
    }
}

@OptIn(InternalComposeUiApi::class)
private fun FontFamily.Resolver.keptTexts() = (platformTypefacesLoader()?.fontCollection as FontCollection).paragraphCache.count

private const val TYPED_AFTER = "1 [Am]There is a "
private val SONG = "{title: A Song Typed Into}\n{artist: Campfire Tests}\n" +
    (1..60).joinToString("\n") { "$it [Am]There is a [C]house in [D]New Or[F]leans they [Am]call the [C]Rising [E7]Sun" } +
    // Skia passes over a text ending as the last one it kept, so the song ends as none of its other lines does.
    "\n{comment: Let the last chord ring until it has faded away}"
private const val LETTERS = 32
private const val FRAME_NANOS = 16_000_000L
