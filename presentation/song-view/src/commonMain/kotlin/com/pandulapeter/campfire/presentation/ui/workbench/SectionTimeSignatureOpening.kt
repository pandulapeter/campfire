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
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf

/**
 * One opening of a section's time signature sheet, which its picks share as the song's meter pill's share a
 * [TimeSignatureSheetOpening]: each is worked out from the draft as it was when the sheet opened ([opened]), so that a meter
 * the section's style is not of, picked and picked back, takes nothing away, and all of them are one undo step, this
 * opening (compared by identity) being their merge.
 */
internal class SectionTimeSignatureOpening(private val opened: String) {

    /**
     * The opened draft with the section at [section] in [timeSignature] (`ChordLane.withTimeSignature`, [builtInOf] reading
     * a built-in's id). The section opening the song plays in the song's meter, so its pick is the song's meter pill's,
     * refitting the styles of the song's meter as that one does ([BackingDraftText.withTimeSignature]).
     */
    fun picked(section: Int, timeSignature: TimeSignature, builtInOf: (id: String) -> BackingStyle?): String {
        val reading = BackingDraftReading(opened)
        val lane = chordLaneOf(reading, tabs = null) ?: return opened
        val environment = lane.sections.getOrNull(section)?.environment ?: return opened
        if (reading.sectionTimings.getOrNull(environment)?.isOpening != false) {
            return BackingDraftText.withTimeSignature(opened, timeSignature, reading.styles.filter { it.fits(reading.timeSignature) })
        }
        return lane.withTimeSignature(opened, section, timeSignature, builtInOf)
    }
}
