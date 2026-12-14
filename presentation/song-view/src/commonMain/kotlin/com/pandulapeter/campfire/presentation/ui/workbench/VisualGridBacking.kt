/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.backing.songSectionProgressOf
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.styleAt
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.tabHeardOf

/**
 * The backing the Visual pane's song is drawn under, read as song details reads its own (`rememberGridBacking`) from the
 * draft [reading] at the last [beat] heard (null while nothing plays), so that the page follows it with song details'
 * own machinery (`BackingFollower`): the bars in the order the loop hears them ([GridBacking.heardBars], by which what was
 * played is dimmed), the chord and the words heard over a sung syllable ([GridBacking.heardSung]), how far the part heard
 * has played ([GridBacking.progressOf]), and the play buttons of the parts' heads ([play], none without the backing), each
 * playing the song from its part's first bar (a hidden grid's: the first it is heard under a part played over it) and
 * showing stop on the part heard. The grid lines' own light is the chord
 * lane's, which draws the pane's grids. Each part's style ([GridBacking.styleOf]) is named on a chip beside its play
 * button that opens the song's styles for it ([opener]): the one place a song's styles are picked, song details only
 * playing them. A tab's head plays the song from it where the song plays it at its place, else loops it alone
 * ([BackingSession.playTab]), its bar and moment heard lit as on song details ([GridBacking.heardTab]); its tabs are read
 * for [tabs], the reader the pane's loop is handed, its ABC tunes are [tunes], the loop's, and [tabAlone] names the tab
 * looping alone (`BackingLoop.onlyTab`).
 */
internal fun visualGridBackingOf(
    reading: BackingDraftReading,
    beat: () -> MetronomeBeat?,
    play: VisualSectionPlay?,
    opener: SongStyleOpener?,
    builtIns: List<Pair<String, BackingStyle>>?,
    tabs: TabPlayer?,
    tunes: Map<Int, PlayableTune>,
    tabAlone: () -> Int?,
): GridBacking? {
    val grids = songGridBackingOf(reading.song, reading.text, builtIns, tabs, tunes) ?: return null
    fun heardBar() = beat()?.accompanimentBar?.let { grids.heardAt(it, tabAlone()) }
    fun tuneOf(place: BackingPlace) = (place as? BackingPlace.Tune)?.text?.let(grids::tuneWritten)
    fun playStateOf(place: BackingPlace) = play?.stateOf(place, beat(), heardBar()?.asHeardBy(place, grids), tabAlone(), tuneOf(place)) ?: BackingPlayState.Stopped
    return GridBacking(
        playStateOf = ::playStateOf,
        heardBars = grids.heard,
        litBar = { null },
        heardBeat = beat,
        heardTab = { heardBar()?.let { bar -> tabHeardOf(bar, grids.tabs[bar.environment], isAlone = tabAlone() != null) } },
        heardSung = {
            beat()?.let { heard ->
                heardBar()?.let { bar ->
                    grids.sungHeardAt(bar, fraction = beatFractionOf(heard.beatIndex, heard.timeSignature.beats), tabAlone = tabAlone())
                }
            }
        },
        progressOf = { place, barFraction ->
            songSectionProgressOf(
                heard = tabAlone()?.let(grids::heardOfTab) ?: grids.heard,
                loopBar = beat()?.accompanimentBar,
                environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
                sung = (place as? BackingPlace.Sung)?.ordinal,
                barFraction = barFraction,
                tab = (place as? BackingPlace.Tab)?.environment,
                tune = tuneOf(place),
            )
        },
        styleOf = grids::styleAt,
        isPressedBySpace = { false },
        isPlayable = { true },
        onPlayStop = { place ->
            play?.toggle(
                place = place,
                firstBar = when (place) {
                    // A hidden grid plays at no place of its own: from the first bar it is heard under a part played over it.
                    is BackingPlace.Grids -> grids.firstBarOf(place.environments) ?: grids.heard.indexOfFirst { !it.isTab && it.environment in place.environments }.takeIf { it >= 0 }
                    is BackingPlace.Sung -> grids.firstBarOfSung(place.ordinal)
                    is BackingPlace.Tab -> grids.firstBarOfTab(place.environment)
                    is BackingPlace.Tune -> grids.firstBarOfTune(place.text)
                },
                state = playStateOf(place),
                tune = tuneOf(place),
            )
        },
        onStyleSelected = opener?.let { { place -> it.openStyles(place) } },
    )
}

/**
 * This bar as the play button of [place] reads it: a hidden grid, played at no place of its own, is heard under the
 * parts played over it, so its button shows stop while they play its bars as a grid's shows stop at its own place.
 */
private fun SongHeardBar.asHeardBy(place: BackingPlace, grids: SongGridBacking) =
    if (place is BackingPlace.Grids && !isTab && environment in place.environments && grids.firstBarOf(place.environments) == null) copy(sung = null) else this
