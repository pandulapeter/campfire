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
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/**
 * How song details plays its songs' backings (`ui/backing`'s [SongBackingPlayback], one song at a time) and picks their
 * sections' grooves among the song's ([pick], the sheet [SongGroovesHost] opens), starts new ones ([startFrom]), or edits
 * them ([grooveSheet]). None with the Backing tracks feature off, nor over
 * an import preview, which has no metronome; in read only mode the grooves are not picked ([canPickGrooves]).
 */
@Stable
class SongBackingControls(
    val playback: SongBackingPlayback,
    val player: BackingPlayer,
    val builtIns: StateFlow<List<Pair<String, BackingStyle>>?>,
    val canPickGrooves: Boolean,
    private val stopSound: () -> Unit,
) {
    /** The section whose sheet of the song's grooves is open ([SongGroovesHost]), or null while none is. */
    var pick by mutableStateOf<SongGroovePick?>(null)

    /** The section a new groove is being started for ([SongGrooveStartHost]), from its New groove, or null. */
    var startFrom by mutableStateOf<SongGroovePick?>(null)

    /** The groove sheet open ([SongGrooveSheetHost]), from a row's Edit groove or a new groove started, or null. */
    var grooveSheet by mutableStateOf<SongGrooveOpening?>(null)

    /**
     * Where a groove is edited in place of its sheet, while there is room to show it beside the song (the song editor's
     * Visual pane in a wide window): a row's Edit groove and a new groove started reach it rather than the groove sheet.
     */
    var inPlace by mutableStateOf<((SongGrooveOpening) -> Unit)?>(null)

    /**
     * Opens the groove sheet as [opening] says, or hands it to the groove edited in place ([inPlace]), which plays on as it
     * was. A backing its song plays on the engine is handed over to the sheet, whose
     * loop plays on from the next bar line ([SongBackingPlayback.handOver]); otherwise that backing (one still being
     * arranged) and the song's click, which the sheet covers the dock of and has no control to stop, are stopped.
     */
    fun openGrooveSheet(opening: SongGrooveOpening) {
        inPlace?.let { edit ->
            println(if (opening.start == null) "Song groove edited in place" else "Song groove made in place")
            return edit(opening)
        }
        println(if (opening.start == null) "Song groove sheet opened" else "Song groove sheet opened on a new groove")
        if (!playback.handOver(opening.pick.fileName)) {
            playback.stop(opening.pick.fileName)
            stopSound()
        }
        grooveSheet = opening
    }

    /** What plays each composed page's backing from the loop's first bar, by its song's file name: what Space starts. */
    val starts = mutableStateMapOf<String, () -> Unit>()

    /**
     * The name of the part each composed page's backing is heard in (its section's label), by its song's file name: what
     * the dock's Stop tells a screen reader. Read on every beat, it works the name out only as the part changes; null
     * while no part is heard (the count-in) or the part has no name.
     */
    val heardParts = mutableStateMapOf<String, () -> String?>()

    /** Whether Space plays and stops the song scrolling by itself rather than its backing, written by the screen. */
    var isAutoScrollTaking: () -> Boolean = { false }
}

/** The [SongBackingControls] of the screen, provided around its pages. */
val LocalSongBackingControls = staticCompositionLocalOf<SongBackingControls?> { null }
