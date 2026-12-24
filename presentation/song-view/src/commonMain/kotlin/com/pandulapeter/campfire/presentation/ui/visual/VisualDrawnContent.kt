/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.imageSizesOf
import com.pandulapeter.campfire.presentation.ui.pictures.loadSizesOf
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.LocalSectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SectionMotion
import com.pandulapeter.campfire.presentation.ui.songView.SongLyrics
import kotlinx.coroutines.delay

/**
 * A tab, a tune, or a picture of the Visual pane's song drawn by song details' own song view ([SongLyrics]) from [text],
 * the run's lines as [drawing] reads them: read only, one column, as wide as the row over it (a part's head at most). Its model is built in place, as
 * it is a few lines, and again only when they change, which typing on the pane never does; a tune is engraved off the
 * main thread by the song view, its text drawn until it arrives. What the pane's part provides for its own lines (the
 * backing heard, the part's dimming) is taken away, since the song view would read it as its own sections'; only the
 * tabs [tabs] drawn keep the light of the bar and moment heard ([drawnTabBackingOf]).
 */
@Composable
internal fun VisualDrawnContent(
    modifier: Modifier = Modifier,
    drawing: VisualContentDrawing,
    text: String,
    tabs: List<Int> = emptyList(),
) {
    val pageBacking = LocalGridBacking.current
    val tabBacking = remember(pageBacking, tabs) { pageBacking?.takeIf { tabs.isNotEmpty() }?.let { drawnTabBackingOf(it, tabs) } }
    val imageLoader = LocalSongImageLoader.current
    val imageSizes by imageLoader.sizes.collectAsStateWithLifecycle()
    val inputs = drawing.inputsOf(text, imageSizesOf(text, imageSizes))
    val model = remember(drawing, inputs) { drawing.modelOf(inputs) }
    LaunchedEffect(text, imageLoader) { imageLoader.loadSizesOf(listOf(text)) }
    CompositionLocalProvider(
        LocalGridBacking provides tabBacking,
        LocalBackingFollower provides null,
        LocalSectionPlays provides null,
    ) {
        // The room under it is the room a quiet row leaves under its words, so that the next part's head stands as far
        // below a drawn tab as below a row.
        BoxWithConstraints(modifier = modifier.widthIn(max = PART_HEAD_MAX_WIDTH).fillMaxWidth().padding(bottom = 12.dp)) {
            SongLyrics(
                model = model,
                availableWidth = maxWidth,
                sectionMotion = SectionMotion.NONE,
                lineSpacing = LocalVisualLineSpacing.current,
                isSingleColumn = true,
            )
        }
    }
}

/**
 * [value] as it rests: while [isTyping], only once it has not changed for [REST_MILLIS], so that a tab or a tune typed as
 * written is drawn again once the typing pauses rather than for every letter; at once otherwise.
 */
@Composable
internal fun <T> rememberRested(value: T, isTyping: Boolean): T {
    var rested by remember { mutableStateOf(value) }
    LaunchedEffect(value, isTyping) {
        if (isTyping) delay(REST_MILLIS)
        rested = value
    }
    return if (isTyping) rested else value
}

/** How long typing as written pauses before what it changed is drawn again, as long as the Text pane's checks wait. */
private const val REST_MILLIS = 500L
