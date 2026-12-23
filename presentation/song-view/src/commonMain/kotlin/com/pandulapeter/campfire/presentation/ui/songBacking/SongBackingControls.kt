/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingHeardLine
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/**
 * How song details and the song editor play their songs' backings (`ui/backing`'s [SongBackingPlayback], one song at a
 * time), and how the editor's Visual pane picks its sections' styles among the song's ([pick], the sheet [SongStylesHost]
 * opens), starts new ones ([startFrom]), or edits them ([styleSheet]); song details only plays them. None with the
 * Backing tracks feature off, nor over an import preview, which has no metronome. Only a screen that [holdsPause] (song
 * details, which shows, resumes, and forgets one) has a song paused by an interruption ([SongBackingPlayback.play]).
 */
@Stable
class SongBackingControls(
    val playback: SongBackingPlayback,
    val player: BackingPlayer,
    val builtIns: StateFlow<List<Pair<String, BackingStyle>>?>,
    val holdsPause: Boolean,
    private val stopSound: () -> Unit,
) {
    /** The section whose sheet of the song's styles is open ([SongStylesHost]), or null while none is. */
    var pick by mutableStateOf<SongStylePick?>(null)

    /** The section a new style is being started for ([SongStyleStartHost]), from its New style, or null. */
    var startFrom by mutableStateOf<SongStylePick?>(null)

    /** The style sheet open ([SongStyleSheetHost]), from a row's Edit style or a new style started, or null. */
    var styleSheet by mutableStateOf<SongStyleOpening?>(null)

    /**
     * Where a style is edited in place of its sheet, while there is room to show it beside the song (the song editor's
     * Visual pane in a wide window): a row's Edit style and a new style started reach it rather than the style sheet.
     */
    var inPlace by mutableStateOf<((SongStyleOpening) -> Unit)?>(null)

    /**
     * Opens the style sheet as [opening] says, or hands it to the style edited in place ([inPlace]), which plays on as it
     * was. Otherwise what plays (the Visual pane's transport, a click), which the sheet covers the controls of, is stopped.
     */
    fun openStyleSheet(opening: SongStyleOpening) {
        inPlace?.let { edit ->
            println(if (opening.start == null) "Song style edited in place" else "Song style made in place")
            return edit(opening)
        }
        println(if (opening.start == null) "Song style sheet opened" else "Song style sheet opened on a new style")
        playback.stop(opening.pick.fileName)
        stopSound()
        styleSheet = opening
    }

    /**
     * What plays each composed page's backing from where it was paused, else from the loop's first bar, by its song's file
     * name: what Space and the backing button start.
     */
    val starts = mutableStateMapOf<String, () -> Unit>()

    /**
     * Answers the media session's presses ([SongBackingPlayback.answerSessionRequests]), its Play playing the held pause
     * again as the backing button would ([starts]), for as long as the screen holding the pause calls it.
     */
    suspend fun answerSessionRequests(): Nothing = playback.answerSessionRequests { fileName ->
        starts[fileName]?.invoke() ?: println("Song backing: no page plays the paused song")
    }

    /**
     * The name of the part each composed page's backing is heard in (its section's label), by its song's file name: what
     * the backing button's Stop tells a screen reader. Read on every beat, it works the name out only as the part
     * changes; null while no part is heard (the count-in) or the part has no name.
     */
    val heardParts = mutableStateMapOf<String, () -> String?>()

    /**
     * The line each composed page's backing plays, by its song's file name, a held one's where it is paused: what the
     * audience's screen follows. Read on every beat; null while no line is heard (the count-in).
     */
    val heardLines = mutableStateMapOf<String, () -> BackingHeardLine?>()

    /** Whether Space plays and stops the song scrolling by itself rather than its backing, written by the screen. */
    var isAutoScrollTaking: () -> Boolean = { false }
}

/** The [SongBackingControls] of the screen, provided around its pages. */
val LocalSongBackingControls = staticCompositionLocalOf<SongBackingControls?> { null }
