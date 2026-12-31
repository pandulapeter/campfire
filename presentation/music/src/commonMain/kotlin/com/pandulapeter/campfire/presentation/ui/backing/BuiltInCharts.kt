/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.presentation.resources.Res
import kotlin.coroutines.cancellation.CancellationException
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * The progressions the Backing screen's Replace… offers beside the library's songs, each a ChordPro file in
 * `composeResources/files/charts` of a `{title}`, a `{key}` (C, or A minor), a `{tempo}`, a `{time}`, and one grid
 * labelled with that title, which heads the section once taken, so a progression is nothing a user could not write.
 * Nothing stores an id: a progression taken is a copy, so the files may change or go. The title is shown as written, in
 * every language, as a built-in style's label is: half of them are Roman numerals.
 */
object BuiltInCharts {

    /** Every progression's id, in the order the sheet offers them. */
    val ids = listOf(
        "twelve-bar-blues",
        "quick-change-blues",
        "minor-blues",
        "eight-bar-blues",
        "pop",
        "doo-wop",
        "three-chord",
        "two-five-one",
        "andalusian-cadence",
        "canon",
        "waltz",
        "six-eight-ballad",
    )

    /**
     * Every progression that reads, in [ids]' order: an unreadable file only costs its own row. Its chart is the file
     * without its title, which would otherwise be written into the draft.
     */
    @OptIn(ExperimentalResourceApi::class)
    suspend fun readAll(): List<ChartSong> = ids.mapNotNull { id ->
        try {
            val text = Res.readBytes("$DIRECTORY/$id$EXTENSION").decodeToString()
            val title = ChordProParser.parseMetadata(text).title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val chart = text.lines().filterNot { it.trimStart().startsWith(TITLE_DIRECTIVE) }.joinToString("\n")
            chartSongOf(fileName = id, title = title, artist = "", chart = chart)
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }
    }

    private const val DIRECTORY = "files/charts"
    private const val EXTENSION = ".cho"
    private const val TITLE_DIRECTIVE = "{title"
}
