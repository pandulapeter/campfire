/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.theme.AudienceFonts
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The page an audience reads: [frame] as large as it fits, on black or on white as it asks, whatever the app's theme is.
 * Null is a black screen.
 *
 * It takes no input and shows nothing of the app, only the song. A page is laid out while the one before it is still
 * there, a few milliseconds of every frame, and then turned at once: on the platforms where the performer's page is drawn
 * by the same thread, neither waits for the other.
 *
 * @param insets What the page stays clear of. Its background does not, so that nothing around it is of another color.
 */
@Composable
fun AudienceScreen(
    modifier: Modifier = Modifier,
    frame: AudienceFrame?,
    insets: WindowInsets = WindowInsets(0),
) {
    val turn = remember { AudiencePageTurn() }
    Box(modifier = modifier.fillMaxSize().drawBehind { drawRect(turn.background) }.windowInsetsPadding(insets)) {
        AudiencePage(turn = turn, frame = frame)
    }
}

@Composable
private fun AudiencePage(turn: AudiencePageTurn, frame: AudienceFrame?) = BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val screen = Size(width = constraints.maxWidth.toFloat(), height = constraints.maxHeight.toFloat())
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val localeList = LocalLocaleList.current
    val textMeasurer = remember(fontFamilyResolver, localeList) { TextMeasurer(fontFamilyResolver, localeList, Density(1f, 1f), LayoutDirection.Ltr, cacheSize = 0) }
    // Without what is played of it, which moves on while the page is being set and must not start that over.
    val pageFrame = remember(frame) { frame?.copy(playedSections = emptyList()) }
    val playedSections by rememberUpdatedState(frame?.playedSections.orEmpty())
    AudienceFonts { fontFamily: FontFamily? ->
        LaunchedEffect(pageFrame, screen, textMeasurer, fontFamily) {
            var pause = TimeSource.Monotonic.markNow()
            val page = pageFrame?.let {
                AudienceTypesetter(textMeasurer = textMeasurer, fontFamily = fontFamily, colors = audienceColorsOf(pageFrame)).prepare(
                    frame = pageFrame,
                    screen = screen,
                    previousSize = turn.textSizeFor(pageFrame, screen),
                    breathe = {
                        if (pause.elapsedNow() > WORK_PER_FRAME) {
                            withFrameNanos { }
                            pause = TimeSource.Monotonic.markNow()
                        }
                    },
                )
            }
            page?.highlight?.set(playedSections)
            launch { turn.show(frame = pageFrame, page = page, screen = screen) }
            if (page != null) snapshotFlow { playedSections }.collectLatest(page.highlight::moveTo)
        }
    }
    // Drawn rather than composed, so what it says has to be said.
    val words = frame?.sections.orEmpty().flatMap { section -> listOfNotNull(section.heading) + section.lines.map { it.text } }.joinToString("\n")
    Canvas(modifier = Modifier.fillMaxSize().semantics { if (words.isNotEmpty()) text = AnnotatedString(words) }) { with(turn) { draw() } }
}

/** What the page being prepared takes of a frame at most, a quarter of one at 60 a second. */
private val WORK_PER_FRAME = 4.milliseconds
