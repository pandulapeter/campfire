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

import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SongSungLines
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.presentation.ui.backing.songSectionProgressOf
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.styleAt
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.BackingHearingOf
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.tabHeardOf

/**
 * The backing the Visual pane's song is drawn under, read as song details reads its own (`rememberGridBacking`) from what
 * the draft plays ([grids]) and how its words are sung to it now ([sungLines], read as they are heard, since they change
 * with most letters typed) at the last [beat] heard (null while nothing plays), so that the page follows it with song details'
 * own machinery (`BackingFollower`): the bars in the order the loop hears them ([GridBacking.heardBars], by which what was
 * played is dimmed), the chord and the words heard over a sung syllable ([GridBacking.heardSung]), how far the part heard
 * has played ([GridBacking.progressOf]), and the play buttons of the parts' heads ([play], none without the backing), each
 * playing the song from its part's first bar (a hidden grid's: the first it is heard under a part played over it) and
 * showing stop on the part heard. The grid lines' own light is the chord
 * lane's, which draws the pane's grids. Each part's style ([GridBacking.styleOf]) is named on a chip beside its play
 * button that opens the song's styles for it ([opener]): the one place a song's styles are picked, song details only
 * playing them. A tab's head plays the song from it where the song plays it at its place, else loops it alone
 * ([BackingSession.playTab]), its bar and moment heard lit as on song details ([GridBacking.heardTab]), [tabAlone] naming the tab
 * looping alone (`BackingLoop.onlyTab`), and [loop] the loop playing, which knows how long each of its bars lasts.
 */
internal fun visualGridBackingOf(
    grids: SongGridBacking,
    sungLines: () -> SongSungLines,
    beat: () -> MetronomeBeat?,
    play: VisualSectionPlay?,
    opener: SongStyleOpener?,
    tabAlone: () -> Int?,
    loop: () -> BackingLoop?,
): GridBacking {
    fun heardBar() = beat()?.accompanimentBar?.let { grids.heardAt(it, tabAlone()) }
    fun tuneOf(place: BackingPlace) = (place as? BackingPlace.Tune)?.text?.let(grids::tuneWritten)
    fun playStateOf(place: BackingPlace) = play?.stateOf(place, beat(), heardBar()?.asHeardBy(place, grids), tabAlone(), tuneOf(place)) ?: BackingPlayState.Stopped
    return GridBacking(
        playStateOf = ::playStateOf,
        heardBars = grids.heard,
        hearing = BackingHearingOf(
            beat = beat,
            tab = { heardBar()?.let { bar -> tabHeardOf(bar, grids.tabs[bar.environment], isAlone = tabAlone() != null) } },
            sung = {
                beat()?.let { heard ->
                    heardBar()?.let { bar ->
                        // The beat names the song's bar; how long it lasts is the loop's to say, by the loop's own bar.
                        val playing = loop()
                        val loopBar = heard.accompanimentBar?.let { playing?.loopBarOf(it) }
                        grids.sungHeardAt(bar, fraction = playing.beatFractionOf(loopBar, heard), tabAlone = tabAlone(), sungLines = sungLines())
                    }
                }
            },
        ),
        progressOf = { place, barFraction ->
            songSectionProgressOf(
                heard = tabAlone()?.let(grids::heardOfTab) ?: grids.heard,
                loopBar = beat()?.accompanimentBar,
                environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
                sung = (place as? BackingPlace.Sung)?.ordinal,
                barFraction = barFraction,
                tabs = (place as? BackingPlace.Tabs)?.environments.orEmpty(),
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
                    is BackingPlace.Grids -> grids.firstBarOf(place.environments) ?: grids.firstBarHeardOf(place.environments)
                    is BackingPlace.Sung -> grids.firstBarOfSung(place.ordinal)
                    is BackingPlace.Tabs -> grids.firstBarOfTabs(place.environments)
                    is BackingPlace.Tune -> grids.firstBarOfTune(place.text)
                },
                state = playStateOf(place),
                tune = tuneOf(place),
                loneTab = (place as? BackingPlace.Tabs)?.let { grids.firstPlayableTabOf(it.environments) },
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
    if (place is BackingPlace.Grids && isGrid && environment in place.environments && grids.firstBarOf(place.environments) == null) copy(sung = null) else this
