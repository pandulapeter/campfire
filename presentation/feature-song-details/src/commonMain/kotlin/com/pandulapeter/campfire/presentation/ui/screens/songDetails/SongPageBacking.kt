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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlayback
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingSection
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.SongSpaceBackings
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.backing.songSectionPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.songSectionProgressOf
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
 * sections' grooves among the song's ([pick], the sheet [SongGroovesHost] opens), starts new ones ([startFrom]), or edits
 * them ([grooveSheet]). None with the Backing tracks feature off, nor over
 * an import preview, which has no metronome; in read only mode the grooves are not picked ([canPickGrooves]).
 */
@Stable
internal class SongBackingControls(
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
     * Opens the groove sheet as [opening] says. A backing its song plays on the engine is handed over to the sheet, whose
     * loop plays on from the next bar line ([SongBackingPlayback.handOver]); otherwise that backing (one still being
     * arranged) and the song's click, which the sheet covers the dock of and has no control to stop, are stopped.
     */
    fun openGrooveSheet(opening: SongGrooveOpening) {
        println(if (opening.start == null) "Song groove sheet opened" else "Song groove sheet opened on a new groove")
        if (!playback.handOver(opening.pick.fileName)) {
            playback.stop(opening.pick.fileName)
            stopSound()
        }
        grooveSheet = opening
    }

    /** What plays each composed page's backing from the loop's first bar, by its song's file name: what Space starts. */
    val starts = mutableStateMapOf<String, () -> Unit>()

    /** Whether Space plays and stops the song scrolling by itself rather than its backing, written by the screen. */
    var isAutoScrollTaking: () -> Boolean = { false }
}

/**
 * The grooves sheet of the [place] of the song [fileName] (one heading's: a grid, a section's lone rows, or a lyric
 * section sung over a grid), which plays [groove] in [timeSignature], the song's [text] being played as [playback] (what
 * its groove sheet plays it at).
 */
@Immutable
internal data class SongGroovePick(
    val fileName: String,
    val text: String,
    val place: BackingPlace,
    val groove: SongGridGroove,
    val timeSignature: TimeSignature,
    val playback: SongPlayback,
    val gridGroove: SongGridGroove?,
)

/**
 * The groove sheet of [pick]'s section, editing the song's groove named [groove] (the song's own where null), or a new
 * groove made for the section from [start].
 */
@Immutable
internal data class SongGrooveOpening(val pick: SongGroovePick, val groove: String?, val start: GrooveStart?)

/** The [SongBackingControls] of the screen, provided around its pages. */
internal val LocalSongBackingControls = staticCompositionLocalOf<SongBackingControls?> { null }

/** A page's song as its backing plays it: its file's [text], at the pitch and tempo of its [playback]. */
@Immutable
internal data class SongPageBacking(
    val fileName: String,
    val text: String,
    val playback: SongPlayback,
)

/**
 * The screen's [SongBackingControls], or null where it plays no backing ([isEnabled]). Whether the page the screen
 * [destination] reads ([readFileName]) has a backing Space would play ([SongBackingControls.starts]) is told to the
 * shortcuts lists ([SongSpaceBackings]), so that they name Space by the song rather than by the feature alone.
 */
@Composable
internal fun rememberSongBackingControls(
    holders: SongDetailsHolders,
    isEnabled: Boolean,
    isReadOnly: Boolean,
    destination: CampfireDestination.SongDetails,
    readFileName: String?,
): SongBackingControls? {
    val metronome = holders.metronomeController
    val controls = remember(metronome, holders.backingGrooves, isEnabled, isReadOnly) {
        if (isEnabled) {
            SongBackingControls(
                playback = metronome.songBackingPlayback,
                player = metronome.backingPlayer,
                builtIns = holders.backingGrooves.builtIns,
                canPickGrooves = !isReadOnly,
                stopSound = metronome::stopSound,
            )
        } else {
            null
        }
    }
    val hasBacking = readFileName != null && controls?.starts?.containsKey(readFileName) == true
    LaunchedEffect(metronome.songSpaceBackings, destination, hasBacking) { metronome.songSpaceBackings.report(destination, hasBacking) }
    return controls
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
    val startFromTop: (() -> Unit)? = remember(controls, grids, page.fileName) {
        val first = grids.heard.firstOrNull() ?: return@remember null
        val section = SongBackingSection(environments = if (first.sung == null) listOf(first.environment) else emptyList(), firstBar = 0, sung = first.sung)
        val start = { currentPage.let { controls.playback.play(it.fileName, it.text, it.playback, section) } }
        start
    }
    DisposableEffect(controls, page.fileName, startFromTop) {
        if (startFromTop != null) controls.starts[page.fileName] = startFromTop
        onDispose { if (controls.starts[page.fileName] === startFromTop) controls.starts.remove(page.fileName) }
    }
    return remember(controls, grids, page.fileName) {
        fun heardBeatOfThisSong(): MetronomeBeat? = heardBeat.value.takeIf { playingSong.value == page.fileName }
        fun heardBar() = heardBeatOfThisSong()?.accompanimentBar?.let(grids::heardAt)

        // A grid lights only where it is heard at its own place, never while a lyric section is sung over it.
        fun litBar() = heardBar()?.takeIf { it.sung == null }
        fun heardSung(): SungHeard? {
            val beat = heardBeatOfThisSong() ?: return null
            val bar = beat.accompanimentBar?.let(grids::heardAt) ?: return null
            return grids.sungLines.heardAt(bar, fraction = beatFractionOf(beat.beatIndex, beat.timeSignature.beats))
        }
        fun progressOf(place: BackingPlace, barFraction: Float): Float? = songSectionProgressOf(
            heard = grids.heard,
            loopBar = heardBeatOfThisSong()?.takeIf { isPlaying.value }?.accompanimentBar,
            environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
            sung = (place as? BackingPlace.Sung)?.ordinal,
            barFraction = barFraction,
        )
        fun playStateOf(place: BackingPlace): BackingPlayState {
            val section = backingSectionOf(grids, place)
            return songSectionPlayStateOf(
                environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
                isThisSong = playingSong.value == page.fileName,
                isPlaying = isPlaying.value,
                heardBeat = heardBeat.value,
                heard = heardBar(),
                // A section is the one pressed where its first bar is the one asked for, so that a start from the loop's
                // first bar (Space) waits on the chip of the section holding it, as a press of that chip would.
                pending = pending.value?.takeIf { it.firstBar == section?.firstBar }?.let { section },
                sung = (place as? BackingPlace.Sung)?.ordinal,
            )
        }

        // Space stops the backing from whichever chip shows stop, and starts it from the one of the loop's first bar.
        fun isPressedBySpace(place: BackingPlace) = when (
            spaceActionOf(isBackingActive = playingSong.value == page.fileName, isAutoScrollTaking = controls.isAutoScrollTaking(), hasBacking = true)
        ) {
            SpaceAction.STOP_BACKING -> playStateOf(place).isStoppable
            SpaceAction.START_BACKING -> backingSectionOf(grids, place)?.firstBar == 0
            SpaceAction.TOGGLE_AUTO_SCROLL, SpaceAction.NONE -> false
        }
        fun grooveOf(place: BackingPlace) = when (place) {
            is BackingPlace.Grids -> place.environments.firstOrNull()?.let(grids.grooves::get)
            is BackingPlace.Sung -> grids.grooveOfSung(place.ordinal)
        }
        fun timeSignatureOf(place: BackingPlace) = when (place) {
            is BackingPlace.Grids -> grids.timeSignatureOf(place.environments.firstOrNull())
            is BackingPlace.Sung -> grids.timeSignatureOfSung(place.ordinal)
        }
        GridBacking(
            playStateOf = ::playStateOf,
            heardBars = grids.heard,
            litBar = ::litBar,
            heardBeat = ::heardBeatOfThisSong,
            heardSung = ::heardSung,
            progressOf = ::progressOf,
            grooveOf = ::grooveOf,
            isPressedBySpace = ::isPressedBySpace,
            onPlayStop = { place ->
                val current = currentPage
                val section = backingSectionOf(grids, place)
                when {
                    playStateOf(place).isStoppable -> controls.playback.stop(current.fileName)
                    section != null -> controls.playback.play(current.fileName, current.text, current.playback, section)
                }
            },
            onGrooveSelected = if (controls.canPickGrooves) {
                { place ->
                    grooveOf(place)?.let {
                        val gridGroove = (place as? BackingPlace.Sung)?.let { sung -> grids.gridGrooveOfSung(sung.ordinal) }
                        controls.pick = SongGroovePick(page.fileName, currentPage.text, place, it, timeSignatureOf(place), currentPage.playback, gridGroove)
                    }
                }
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
