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
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change.Setting
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf

/**
 * One opening of a change's sheet, for a time signature standing before a bars part: that line is the part's own meter, so
 * the part loses a style that is not of the new one, as it does where its own sheet sets the meter. Each pick is worked out
 * from the draft as it was when the sheet opened ([opened]), as [SectionTimeSignatureOpening]'s are, so that a meter picked
 * and picked back takes nothing away.
 */
internal class ChangeTimeOpening(private val opened: String) {

    /**
     * The opened draft with [change] set to [value], or taken out where [value] is null, the bars part it leads, or the
     * hidden grid the lyric part it leads is sung over, left without a style its meter then does not fit ([builtInOf]
     * reads a built-in's id). Any other change, and one leading neither, is only written.
     */
    fun written(change: SongBlockContent.Change, value: String?, builtInOf: (id: String) -> BackingStyle?): String {
        // Found again in the opened draft: one written over several lines is on a single one once a value is picked.
        val own = ChordProBlockChanges.changeAt(opened, change.line)?.takeIf { it.setting == change.setting } ?: return opened
        val edited = (if (value == null) ChordProBlockChanges.withChangeRemoved(opened, own) else ChordProBlockChanges.withChangeWritten(opened, own, value)) ?: return opened
        if (own.setting != Setting.TIME) return edited
        val reading = BackingDraftReading(opened)
        val block = ChordProSongBlocks.blocksOf(opened).firstOrNull { own.line in it.leadLine until it.firstLine } ?: return edited
        // A lyric part's meter is the one its hidden grid is heard in, so that grid's style is fitted as a bars part's.
        val environment = block.grids.firstOrNull()
            ?: reading.lyricSections.firstOrNull { it.block == block.pieces.firstOrNull() }?.grid
            ?: return edited
        val lane = chordLaneOf(reading, tabs = null) ?: return edited
        val section = lane.sections.indexOfFirst { it.environment == environment }
        val meter = timeSignatureOf(BackingDraftReading(edited).sectionTimings.getOrNull(environment)?.time) ?: TimeSignature.COMMON_TIME
        return lane.withStyleFitting(opened, edited, section, meter, builtInOf)
    }
}
