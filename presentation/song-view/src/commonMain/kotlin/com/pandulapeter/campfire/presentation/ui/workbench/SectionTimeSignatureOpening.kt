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
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf

/**
 * One opening of a section's time signature sheet, which its picks share as the song's meter pill's share a
 * [TimeSignatureSheetOpening]: each is worked out from the draft as it was when the sheet opened ([opened]), so that a meter
 * the section's groove is not of, picked and picked back, takes nothing away, and all of them are one undo step, this
 * opening (compared by identity) being their merge.
 */
internal class SectionTimeSignatureOpening(private val opened: String) {

    /** The opened draft with the section at [section] in [timeSignature] (`ChordLane.withTimeSignature`, [builtInOf] reading a built-in's id). */
    fun picked(section: Int, timeSignature: TimeSignature, builtInOf: (id: String) -> BackingStyle?): String =
        chordLaneOf(opened)?.withTimeSignature(opened, section, timeSignature, builtInOf) ?: opened
}
