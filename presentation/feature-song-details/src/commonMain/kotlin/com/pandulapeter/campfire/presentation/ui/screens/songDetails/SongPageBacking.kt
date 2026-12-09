/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlayback
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingSection
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.songSectionPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/**
 * How song details plays its songs' backings (`ui/backing`'s [SongBackingPlayback], one song at a time) and picks their
 * sections' grooves ([pick], the sheet [SongGroovePickerHost] opens). None with the Backing tracks feature off, nor over
 * an import preview, which has no metronome; in read only mode the grooves are not picked ([canPickGrooves]).
 */
@Stable
internal class SongBackingControls(
    val playback: SongBackingPlayback,
    val player: BackingPlayer,
    val builtIns: StateFlow<List<Pair<String, BackingStyle>>?>,
    val canPickGrooves: Boolean,
) {
    /** The section whose groove picker is open, or null while none is. */
    var pick by mutableStateOf<SongGroovePick?>(null)
}

/**
 * The groove picker of the [place] of the song [fileName] (one heading's: a grid, a section's lone rows, or a lyric
 * section sung over a grid), which plays [groove] in [timeSignature].
 */
@Immutable
internal data class SongGroovePick(
    val fileName: String,
    val place: BackingPlace,
    val groove: SongGridGroove,
    val timeSignature: TimeSignature,
)

/** The [SongBackingControls] of the screen, provided around its pages. */
internal val LocalSongBackingControls = staticCompositionLocalOf<SongBackingControls?> { null }

/** A page's song as its backing plays it: its file's [text], at the pitch and tempo of its [playback]. */
@Immutable
internal data class SongPageBacking(
    val fileName: String,
    val text: String,
    val playback: SongPlayback,
)

/** The screen's [SongBackingControls], or null where it plays no backing ([isEnabled]). */
@Composable
internal fun rememberSongBackingControls(holders: SongDetailsHolders, isEnabled: Boolean, isReadOnly: Boolean): SongBackingControls? {
    val metronome = holders.metronomeController
    return remember(metronome, holders.backingGrooves, isEnabled, isReadOnly) {
        if (isEnabled) {
            SongBackingControls(
                playback = metronome.songBackingPlayback,
                player = metronome.backingPlayer,
                builtIns = holders.backingGrooves.builtIns,
                canPickGrooves = !isReadOnly,
            )
        } else {
            null
        }
    }
}

/**
 * The backing [page]'s grids show ([GridBacking]) for the song as built ([song]), or null where the screen plays none
 * or no grid of the song has a chord. A playing backing of this song hears every new text or playback from the next beat.
 */
@Composable
internal fun rememberGridBacking(page: SongPageBacking?, song: ChordProSong): GridBacking? {
    val controls = LocalSongBackingControls.current
    if (controls == null || page == null) return null
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val grids = remember(song, page.text, builtIns) { songGridBackingOf(song, page.text, builtIns) } ?: return null
    val currentPage by rememberUpdatedState(page)
    LaunchedEffect(controls, page.fileName) {
        snapshotFlow { currentPage }.drop(1).collect { controls.playback.update(it.fileName, it.text, it.playback) }
    }
    val playingSong = controls.playback.song.collectAsStateWithLifecycle()
    val isPlaying = controls.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat = controls.player.heardBeat.collectAsStateWithLifecycle()
    val pending = controls.playback.pending.collectAsStateWithLifecycle()
    return remember(controls, grids, page.fileName) {
        fun heardBeatOfThisSong(): MetronomeBeat? = heardBeat.value.takeIf { playingSong.value == page.fileName }
        fun heardBar() = heardBeatOfThisSong()?.accompanimentBar?.let(grids::heardAt)

        // A grid lights only where it is heard at its own place, never while a lyric section is sung over it.
        fun litBar() = heardBar()?.takeIf { it.sung == null }
        fun heardSung(): SungHeard? {
            val beat = heardBeatOfThisSong() ?: return null
            val bar = beat.accompanimentBar?.let(grids::heardAt) ?: return null
            return grids.sungLines.heardAt(bar, fraction = beatFractionOf(beat.beatIndex, grids.timeSignature.beats))
        }
        fun playStateOf(place: BackingPlace) = songSectionPlayStateOf(
            environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
            isThisSong = playingSong.value == page.fileName,
            isPlaying = isPlaying.value,
            heardBeat = heardBeat.value,
            heard = heardBar(),
            pending = pending.value,
            sung = (place as? BackingPlace.Sung)?.ordinal,
        )
        fun grooveOf(place: BackingPlace) = when (place) {
            is BackingPlace.Grids -> place.environments.firstOrNull()?.let(grids.grooves::get)
            is BackingPlace.Sung -> grids.grooveOfSung(place.ordinal)
        }
        GridBacking(
            playStateOf = ::playStateOf,
            litBar = ::litBar,
            heardSung = ::heardSung,
            grooveOf = ::grooveOf,
            onPlayStop = { place ->
                val current = currentPage
                val section = backingSectionOf(grids, place)
                when {
                    playStateOf(place).isStoppable -> controls.playback.stop(current.fileName)
                    section != null -> controls.playback.play(current.fileName, current.text, current.playback, section)
                }
            },
            onGrooveSelected = if (controls.canPickGrooves) {
                { place -> grooveOf(place)?.let { controls.pick = SongGroovePick(page.fileName, place, it, grids.timeSignature) } }
            } else {
                null
            },
        )
    }
}

/** Where a play chip of [place] plays the song's backing [grids] from, or null where it plays nothing. */
private fun backingSectionOf(grids: SongGridBacking, place: BackingPlace): SongBackingSection? = when (place) {
    is BackingPlace.Grids -> grids.firstBarOf(place.environments)?.let { SongBackingSection(place.environments, it) }
    is BackingPlace.Sung -> grids.firstBarOfSung(place.ordinal)?.let { SongBackingSection(emptyList(), it, sung = place.ordinal) }
}

/** Stops a song's backing once the pager rests on another song: one song plays at a time, the one being read. */
@Composable
internal fun SongBackingPageEffect(songs: List<Song>, pagerState: PagerState) {
    val controls = LocalSongBackingControls.current ?: return
    val currentSongs = rememberUpdatedState(songs)
    LaunchedEffect(controls, pagerState) { stopOnPageChange(controls, pagerState, currentSongs) }
}

private suspend fun stopOnPageChange(controls: SongBackingControls, pagerState: PagerState, songs: State<List<Song>>) =
    snapshotFlow { songs.value.getOrNull(pagerState.settledPage)?.fileName }.collect { controls.playback.stopUnless(it) }
