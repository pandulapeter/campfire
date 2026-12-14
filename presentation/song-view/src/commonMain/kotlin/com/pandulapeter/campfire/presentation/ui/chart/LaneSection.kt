/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_hidden_note
import com.pandulapeter.campfire.presentation.resources.backing_hidden_unsung
import com.pandulapeter.campfire.presentation.resources.backing_played_under
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.songView.GridBarProgress
import com.pandulapeter.campfire.presentation.ui.songView.dimmedOncePlayed

/**
 * A grid's section: its head, then its bars. Without the backing ([isBackingShown] false, a song's grid on the Visual
 * pane) its head names no style, no tempo or time signature of its own, and nothing of what is sung over it. The bar
 * heard ([readLitBar], among the lane's bars) and its pass ([readLitPass]) are read here, each section deriving whether
 * it holds that bar, so that a beat recomposes only the section it lights and the one it leaves, never the whole lane.
 *
 * As song details shows a song's backing, the bar heard fills like a progress bar through its beats ([readBeat]), the
 * head's name behind it as evenly through the section ([ChordLane.progressOf]), and what the loop has played on its way
 * round is dimmed: a bar played for the last time while its section has bars ahead, else the whole section, head and
 * bars ([ChordLane.isSectionPlayed]). Each is read only by its drawing or its layer, so a beat recomposes nothing more;
 * stopping fades everything back.
 */
@Composable
internal fun LaneSection(
    lane: ChordLane,
    index: Int,
    songParts: SongChartParts?,
    songStyle: String?,
    isBackingShown: Boolean,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readBeat: () -> MetronomeBeat?,
    headModifier: Modifier,
    handleModifier: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
) {
    val section = lane.sections[index]
    val currentReadLitBar by rememberUpdatedState(readLitBar)
    val currentReadLitPass by rememberUpdatedState(readLitPass)
    val litBar by remember(lane, index) { derivedStateOf { currentReadLitBar()?.takeIf { lane.sectionOf(it) == index } } }
    val litPass by remember(lane, index) { derivedStateOf { if (litBar == null) null else currentReadLitPass() } }
    val isLit = litBar != null
    val currentReadBeat by rememberUpdatedState(readBeat)
    val loopBar = remember { derivedStateOf { currentReadBeat()?.accompanimentBar } }
    val barProgress = remember(lane, index) { GridBarProgress() }
    val progress = remember(lane, index) {
        derivedStateOf { loopBar.value?.let { lane.progressOf(index, it, barFraction = litBar?.let(barProgress::heardOf) ?: 0f) } }
    }
    LaunchedEffect(barProgress) { barProgress.follow(litBar = { litBar }, heardBeat = { currentReadBeat() }) }
    val isPlayed = { loopBar.value?.let { lane.isSectionPlayed(index, it) } == true }
    val sungOver = songParts?.sungOver?.get(section.environment).orEmpty()
    val isUnsung = sungOver.isEmpty()
    val column = Modifier.fillMaxWidth().jumpTarget(PartJump.Grid(index)).followedWhileHeard(
        part = LanePart(index),
        isHeard = { litBar != null && loopBar.value?.let(lane::isFollowedAt) == true },
    )
    Column(modifier = column.dimmedOncePlayed(isPlayed)) {
        SectionHead(
            modifier = headModifier,
            handleModifier = handleModifier,
            title = sectionTitleOf(section, index, songParts?.gridTitles.orEmpty()),
            passes = section.passes,
            styleName = section.styleName?.takeUnless { it == songStyle || !isBackingShown },
            timing = sectionTimingOf(lane.timings.getOrNull(section.environment)).takeIf { isBackingShown },
            litPass = litPass,
            isLit = isLit,
            isReorderable = isReorderable,
            isHidden = section.isHidden,
            notes = sectionNotesOf(
                isHidden = section.isHidden,
                playedUnder = if (isBackingShown) {
                    songParts?.let { parts -> sungOver.map { sungPartTitleOf(parts, it) to parts.blockOf(it)?.let(PartJump::Lyrics) } }.orEmpty()
                } else {
                    null
                },
            ),
            progress = progress,
            // A hidden grid nothing is played over is heard nowhere, so it has nothing to play.
            place = BackingPlace.Grids(listOf(section.environment)).takeIf { isBackingShown && !(section.isHidden && isUnsung) },
            onEdit = { onSectionClicked(index) },
        )
        SectionBars(
            section = section,
            firstBar = lane.firstBarOf(index),
            progress = barProgress,
            isBarDimmed = { bar -> loopBar.value?.let { lane.isBarPlayed(bar, it) && !lane.isSectionPlayed(index, it) } == true },
            notation = notation,
            onBarClicked = onBarClicked,
            onBarAdded = { onBarAdded(index) },
        )
    }
}

/**
 * What a grid's head says of the parts played over it ([playedUnder], by their titles, each a link to the part where it
 * is found), shown or hidden alike, so that which parts a grid plays under is read off either; neither where the
 * backing is not shown ([playedUnder] null). A hidden one ([isHidden]) says first that the song does not show it, and
 * that no part is played over it yet where none is, since it is then heard nowhere; a shown one plays at its own place.
 */
@Composable
private fun sectionNotesOf(isHidden: Boolean, playedUnder: List<Pair<String, PartJump?>>?) = listOfNotNull(
    HeadNote(stringResource(Res.string.backing_hidden_note)).takeIf { isHidden },
    when {
        playedUnder == null -> null
        playedUnder.isEmpty() -> HeadNote(stringResource(Res.string.backing_hidden_unsung)).takeIf { isHidden }
        else -> headNoteOf(
            text = textResource(Res.string.backing_played_under, playedUnder.map { it.first }.joinIsolated(", ")),
            named = playedUnder.mapNotNull { (name, target) -> target?.let { name to it } },
        )
    },
)

/**
 * What a section's head says of its own tempo and time signature (`{tempo}` and `{time}` lines standing before it), as
 * the dock names a tempo: "90 BPM · 3/4"; null where it has neither, playing on in the one before it.
 */
@Composable
private fun sectionTimingOf(timing: GridSectionTiming?): String? {
    if (timing == null) return null
    val tempo = timing.tempo?.takeIf { timing.hasOwnTempo }?.let { stringResource(Res.string.song_details_tempo, it) }
    val time = timing.time?.takeIf { timing.hasOwnTime }
    return listOfNotNull(tempo, time).takeIf { it.isNotEmpty() }?.joinIsolated(" · ")
}

/** The key a grid section of the lane is followed by ([followedWhileHeard]), apart from a lyric part's block. */
private data class LanePart(val index: Int)
