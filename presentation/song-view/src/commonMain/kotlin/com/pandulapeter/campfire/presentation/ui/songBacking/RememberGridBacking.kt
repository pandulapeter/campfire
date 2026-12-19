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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlays
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingSection
import com.pandulapeter.campfire.presentation.ui.backing.songSectionPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.songSectionProgressOf
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.presentation.ui.songView.tabHeardOf
import kotlinx.coroutines.flow.drop

/**
 * A page's song as its backing plays it: its file's [text], at the pitch and tempo of its [playback], its tabs read for
 * [tabs], the reader the page draws them for (`TabReading.player`), and its ABC tunes as [tunes] heard them
 * ([rememberPlayableTunes]), as its model's plays were (`songBackingPlaysOf`), or are still to hear them
 * ([areTunesPending]).
 */
@Immutable
data class SongPageBacking(
    val fileName: String,
    val text: String,
    val playback: SongPlayback,
    val tabs: TabPlayer?,
    val tunes: Map<Int, PlayableTune> = emptyMap(),
    val areTunesPending: Boolean = false,
)

/**
 * The backing [page]'s grids show ([GridBacking]) for what the song as built plays ([plays], which song details builds
 * with the song's model, away from the main thread, so a page opens with only its styles' names to resolve), or null
 * where the screen plays none or no grid of the song has a chord. A playing backing of this song hears every new text or
 * playback from the next beat.
 */
@Composable
fun rememberGridBacking(page: SongPageBacking?, plays: SongBackingPlays?): GridBacking? {
    val controls = LocalSongBackingControls.current
    if (controls == null || page == null || plays == null) return null
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val grids = remember(plays, builtIns) { songGridBackingOf(plays, builtIns) }
    val currentPage by rememberUpdatedState(page)
    LaunchedEffect(controls, page.fileName) {
        snapshotFlow { currentPage }.drop(1).collect { controls.playback.update(it.fileName, it.text, it.playback, it.tabs, it.tunes) }
    }
    val playingSong = controls.playback.song.collectAsStateWithLifecycle()
    val isPlaying = controls.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat = controls.player.heardBeat.collectAsStateWithLifecycle()
    val pending = controls.playback.pending.collectAsStateWithLifecycle()
    val loop = controls.player.loop.collectAsStateWithLifecycle()
    val tabAlone = controls.playback.tab.collectAsStateWithLifecycle()
    val paused = controls.playback.paused.collectAsStateWithLifecycle()
    val isThisSong = remember(controls, page.fileName) { { playingSong.value == page.fileName } }
    val startFromTop: (() -> Unit)? = remember(controls, grids, page.fileName) {
        val first = grids.heard.firstOrNull() ?: return@remember null
        val section = SongBackingSection(
            environments = if (first.isGridAtPlace) listOf(first.environment) else emptyList(),
            firstBar = 0,
            sung = first.sung,
            tab = first.environment.takeIf { first.isTab && first.sung == null },
        )
        val start = { currentPage.let { controls.playback.playOrResume(it.fileName, it.text, it.playback, it.tabs, section, tunes = it.tunes) } }
        start
    }
    DisposableEffect(controls, page.fileName, startFromTop) {
        if (startFromTop != null) controls.starts[page.fileName] = startFromTop
        onDispose { if (controls.starts[page.fileName] === startFromTop) controls.starts.remove(page.fileName) }
    }
    val heardPart = remember(controls, grids, page.fileName) {
        HeardPartName(
            heardBar = { heardBeat.value?.takeIf { isThisSong() }?.accompanimentBar?.let { loop.value?.songBarOf(it) ?: it }?.let { grids.heardAt(it, tabAlone.value) } },
            text = { currentPage.text },
        )
    }
    DisposableEffect(controls, page.fileName, heardPart) {
        controls.heardParts[page.fileName] = heardPart
        onDispose { if (controls.heardParts[page.fileName] === heardPart) controls.heardParts.remove(page.fileName) }
    }
    return remember(controls, grids, page.fileName) {
        // A loop of one style alone counts its own bars, which the song's are worked out from.
        fun heardBeatOfThisSong(): MetronomeBeat? = heardBeat.value?.takeIf { isThisSong() }?.let { beat ->
            beat.copy(accompanimentBar = beat.accompanimentBar?.let { loop.value?.songBarOf(it) ?: it })
        }
        fun heardBar() = heardBeatOfThisSong()?.accompanimentBar?.let { grids.heardAt(it, tabAlone.value) }

        // A grid lights only where it is heard at its own place, never while a lyric section is sung over it.
        fun litBar() = heardBar()?.takeIf { it.isGridAtPlace }
        fun heardSung(): SungHeard? {
            val beat = heardBeatOfThisSong() ?: return null
            val bar = heardBar() ?: return null
            return grids.sungHeardAt(bar, fraction = beatFractionOf(beat.beatIndex, beat.timeSignature.beats), tabAlone = tabAlone.value)
        }
        fun heardTab() = heardBar()?.let { bar -> tabHeardOf(bar, grids.tabs[bar.environment], isAlone = tabAlone.value != null) }
        fun progressOf(place: BackingPlace, barFraction: Float): Float? = songSectionProgressOf(
            heard = tabAlone.value?.let(grids::heardOfTab) ?: grids.heard,
            loopBar = heardBeatOfThisSong()?.takeIf { isPlaying.value }?.accompanimentBar,
            environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
            sung = (place as? BackingPlace.Sung)?.ordinal,
            occurrence = (place as? BackingPlace.Sung)?.occurrence,
            barFraction = barFraction,
            tab = (place as? BackingPlace.Tab)?.environment,
            tune = (place as? BackingPlace.Tune)?.text?.let(grids::tuneWritten),
        )
        fun playStateOf(place: BackingPlace): BackingPlayState {
            // A tab looping alone counts in and plays with no section pending: its chip shows the wait, then stop.
            if (place is BackingPlace.Tab && isThisSong() && tabAlone.value == place.environment) {
                return backingPlayStateOf(isPlaying = isPlaying.value, heardBeat = heardBeat.value)
            }
            val section = backingSectionOf(grids, place)
            return songSectionPlayStateOf(
                environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
                isThisSong = isThisSong(),
                isPlaying = isPlaying.value,
                heardBeat = heardBeat.value,
                heard = heardBar(),
                // A section is the one pressed where its first bar is the one asked for, so that a start from the loop's
                // first bar (Space) waits on the chip of the section holding it, as a press of that chip would.
                pending = pending.value?.takeIf { it.firstBar == section?.firstBar }?.let { section },
                sung = (place as? BackingPlace.Sung)?.ordinal,
                tab = (place as? BackingPlace.Tab)?.environment,
                tune = (place as? BackingPlace.Tune)?.text?.let(grids::tuneWritten),
                occurrence = (place as? BackingPlace.Sung)?.occurrence,
            )
        }

        // Space pauses the backing, which no chip does, and starts it from where it was paused, else from the loop's first
        // bar: the chip of the section starting there plays the same.
        fun isPressedBySpace(place: BackingPlace): Boolean {
            val pausedBar = paused.value?.takeIf { it.fileName == page.fileName }?.bar
            return when (
                spaceActionOf(isBackingActive = isThisSong(), isBackingPaused = pausedBar != null, isAutoScrollTaking = controls.isAutoScrollTaking(), hasBacking = true)
            ) {
                SpaceAction.START_BACKING -> backingSectionOf(grids, place)?.firstBar == (pausedBar ?: 0)
                SpaceAction.PAUSE_BACKING, SpaceAction.TOGGLE_AUTO_SCROLL, SpaceAction.NONE -> false
            }
        }
        GridBacking(
            playStateOf = ::playStateOf,
            heardBars = grids.heard,
            litBar = ::litBar,
            heardBeat = ::heardBeatOfThisSong,
            heardSung = ::heardSung,
            heardTab = ::heardTab,
            progressOf = ::progressOf,
            styleOf = grids::styleAt,
            isPressedBySpace = ::isPressedBySpace,
            isPlayable = { true },
            onPlayStop = { place -> controls.press(place, currentPage, grids, isStoppable = playStateOf(place).isStoppable, isPlayingThis = playingSong.value == currentPage.fileName) },
            // Song details only plays the song's styles: the editor's Visual pane picks them.
            onStyleSelected = null,
        )
    }
}

/** A press of the play chip of [place] on [page]: a stop where it [isStoppable], else a play of the song from there. */
private fun SongBackingControls.press(place: BackingPlace, page: SongPageBacking, grids: SongGridBacking, isStoppable: Boolean, isPlayingThis: Boolean) {
    val section = backingSectionOf(grids, place)
    val tab = (place as? BackingPlace.Tab)?.environment?.let(grids.tabs::get)
    val reader = page.tabs
    when {
        isStoppable -> if (isPlayingThis) playback.stop(page.fileName) else player.stop()
        section != null -> playback.play(page.fileName, page.text, page.playback, reader, section, tab, page.tunes)
        // A tab its file leaves out of the song's order loops alone: a learner's loop of its pattern or riff.
        tab != null && reader != null -> playback.playTab(page.fileName, page.text, page.playback, reader, tab, page.tunes)
    }
}

/** Where a play chip of [place] plays the song's backing [grids] from, or null where it plays nothing. */
private fun backingSectionOf(grids: SongGridBacking, place: BackingPlace): SongBackingSection? = when (place) {
    is BackingPlace.Grids -> grids.firstBarOf(place.environments)?.let { SongBackingSection(place.environments, it) }
    is BackingPlace.Sung -> grids.firstBarOfSung(place.ordinal, place.occurrence)?.let { SongBackingSection(emptyList(), it, sung = place.ordinal) }
    is BackingPlace.Tab -> grids.firstBarOfTab(place.environment)?.let { SongBackingSection(emptyList(), it, tab = place.environment) }
    is BackingPlace.Tune -> grids.firstBarOfTune(place.text)?.let { SongBackingSection(emptyList(), it, tune = grids.tuneWritten(place.text)) }
}

/**
 * The label of the part [heardBar] is in, of the song [text]: the lyric section played over a grid, else the grid's
 * section. Read on every beat, so the label is worked out (the text parsed) only when the part or the text changes.
 */
private class HeardPartName(private val heardBar: () -> SongHeardBar?, private val text: () -> String) : () -> String? {
    private var named: Triple<BackingPlace, String, String?>? = null

    override fun invoke(): String? {
        val bar = heardBar()?.takeUnless { it.isTune && it.sung == null } ?: return null
        val place = bar.sung?.let(BackingPlace::Sung) ?: when {
            bar.isTab -> BackingPlace.Tab(bar.environment)
            else -> BackingPlace.Grids(listOf(bar.environment))
        }
        val text = text()
        named?.takeIf { it.first == place && it.second === text }?.let { return it.third }
        return sectionLabelOf(text, place).also { named = Triple(place, text, it) }
    }
}
