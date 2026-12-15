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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockTimings
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.chart.SectionTiming
import com.pandulapeter.campfire.presentation.ui.chart.SectionTimingControls

/**
 * A lyric part's tempo and time signature in its Visual sheet, on the grid sheet's controls ([SectionTimingControls],
 * over `ChordProBlockTimings`), whatever the Backing tracks switch says: the dock's tempo and the metronome read them
 * without the backing too. The part opening the song's body plays in the song's, so its time signature is the song's
 * meter pill's pick, refitting the styles of the song's meter as that one does. A run of tempo steps is one undo step,
 * as are the picks of one opening of the time signature sheet.
 */
@Composable
internal fun PartTimingControls(reading: BackingDraftReading, block: Int, edits: LaneEdits, isEnabled: Boolean) {
    val timing = remember(reading, block) { ChordProBlockTimings.timingOf(reading.text, block) } ?: return
    SectionTimingControls(
        timing = SectionTiming(
            bpm = timing.tempo?.let(ChordProTempo::parse)?.let(MetronomePattern::coerceBpm) ?: reading.songTempo,
            timeSignature = timeSignatureOf(timing.time) ?: reading.songTimeSignature,
            isOwnTempo = timing.hasOwnTempo,
            isOwnTime = timing.hasOwnTime,
            isOpening = timing.isOpening,
        ),
        onTempoChanged = { bpm ->
            if (isEnabled) {
                println(if (bpm == null) "Visual section tempo reset" else "Visual section tempo set")
                edits.changeTextMerged(PartTempoEdit(block)) { ChordProBlockTimings.withTempo(it, block, bpm?.toString(), songTempo = reading.songTempo.toString()) }
            }
        },
        onTimeSignatureChanged = { picked, sheet ->
            if (isEnabled) {
                println("Visual section time signature set: $picked")
                edits.changeTextMerged(sheet) { current ->
                    if (timing.isOpening) {
                        val opened = BackingDraftReading(current)
                        BackingDraftText.withTimeSignature(current, picked, opened.styles.filter { it.fits(opened.songTimeSignature) })
                    } else {
                        ChordProBlockTimings.withTime(current, block, picked.toString(), songTime = reading.songTimeSignature.toString())
                    }
                }
            }
        },
    )
}

/** What a part's tempo edits merge by: its block, so a run of them on one part is undone as one. */
private data class PartTempoEdit(val block: Int)
