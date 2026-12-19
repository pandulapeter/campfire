/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SongSungOverGridMeterTest {

    private fun gridsOf(text: String) = songGridBackingOf(songBackingPlaysOf(ChordProParser.parse(text), text, tabs = null) ?: error("Nothing played"), builtIns = null)

    @Test
    fun `a chorus sung over a grid plays and is offered styles in the time signature in force at the chorus`() = runTest {
        assertEquals(TimeSignature(3, 4), gridsOf(WALTZ_CHORUS).timeSignatureOfSung(0))
        val loop = backingLoopOf(BackingSource(text = WALTZ_CHORUS), emptyMap(), referencePitch = 440)!!
        assertEquals(TimeSignature(3, 4), loop.accompaniment.spanAt(0)?.timeSignature)
    }

    @Test
    fun `two parts sung over one grid are each offered styles in their own time signature`() {
        val text = WALTZ_CHORUS + "\n{time: 4/4}\n{start_of_chorus}\n{x_campfire_over: Chorus}\n[F]Round [C]again\n{end_of_chorus}\n"
        val grids = gridsOf(text)
        assertEquals(listOf(TimeSignature(3, 4), TimeSignature(4, 4)), listOf(grids.timeSignatureOfSung(0), grids.timeSignatureOfSung(1)))
    }

    @Test
    fun `a hidden grid is in the time signature of the first part sung over it and a shown one in its own`() {
        assertEquals(TimeSignature(3, 4), BackingDraftReading(WALTZ_CHORUS).timeSignatureOf(0))
        assertEquals(TimeSignature(3, 4), gridsOf(WALTZ_CHORUS).timeSignatureOf(0))
        val shown = WALTZ_CHORUS.replace("{x_campfire_hidden}\n", "")
        assertEquals(TimeSignature(4, 4), BackingDraftReading(shown).timeSignatureOf(0))
        assertEquals(TimeSignature(4, 4), gridsOf(shown).timeSignatureOf(0))
    }

    private companion object {
        /** A chorus set to 3/4 on its sheet after Add backing wrote the hidden grid above it, in a 4/4 song. */
        const val WALTZ_CHORUS = "{title: Waltz chorus}\n{time: 4/4}\n{start_of_verse}\n[C]One two [G]three four\n{end_of_verse}\n\n" +
            "{start_of_grid: label=\"Chorus\"}\n{x_campfire_hidden}\n| F | C |\n{end_of_grid}\n\n" +
            "{time: 3/4}\n{start_of_chorus}\n{x_campfire_over: Chorus}\n[F]Round and [C]round\n{end_of_chorus}\n"
    }
}
