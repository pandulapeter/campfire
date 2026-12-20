/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DockPartsTest {

    private val everyRow = DockRows(hasChordRow = true, hasScaleRow = true, hasTempo = true)

    private fun partsOf(rows: DockRows, isOneRow: Boolean = false, budget: Int = 1000) =
        dockPartsOf(rows, dockLayoutOf(rows, budget.dp, isOneRow = isOneRow))

    @Test
    fun `no dock draws no part`() = assertTrue(dockPartsOf(everyRow, layout = null).isEmpty())

    @Test
    fun `two rows put the tempo chip and the card beside the diagrams under the scale row`() = assertEquals(
        setOf(
            DockPart.CHIP_ROW,
            DockPart.CHIP_ROW_SCALES,
            DockPart.DIAGRAM_ROW,
            DockPart.DIAGRAM_ROW_CARD,
            DockPart.FULL_DIAGRAMS,
            DockPart.DIAGRAM_ROW_TEMPO,
        ),
        partsOf(everyRow),
    )

    @Test
    fun `turning the scale suggestions off takes the chip row and keeps the diagram row`() {
        val parts = partsOf(everyRow.copy(hasScaleRow = false))
        assertTrue(DockPart.CHIP_ROW !in parts)
        assertTrue(DockPart.DIAGRAM_ROW in parts)
    }

    @Test
    fun `turning the diagrams off moves the tempo chip into the chip row`() = assertEquals(
        setOf(DockPart.CHIP_ROW, DockPart.CHIP_ROW_SCALES, DockPart.CHIP_ROW_TEMPO),
        partsOf(everyRow.copy(hasChordRow = false)),
    )

    @Test
    fun `smaller diagrams are a part of their own so a new size fades rather than jumps`() =
        assertTrue(DockPart.SMALL_DIAGRAMS in partsOf(everyRow, budget = 0))

    @Test
    fun `one row holds the chord chips and the scale chips together`() =
        assertTrue(DockPart.CHIP_ROW_CHORDS_AND_SCALES in partsOf(everyRow, isOneRow = true))

    @Test
    fun `the metronome alone is the metronome panel with or without the card`() {
        assertEquals(setOf(DockPart.METRONOME_PANEL), partsOf(DockRows(hasChordRow = false, hasScaleRow = false, hasTempo = true)))
        assertEquals(
            setOf(DockPart.METRONOME_PANEL_WITH_CARD),
            partsOf(DockRows(hasChordRow = false, hasScaleRow = false, hasTempo = true, hasInstrumentChip = true)),
        )
        val cardAndTempo = DockRows(hasChordRow = false, hasScaleRow = false, hasTempo = true, hasInstrumentChip = true)
        assertEquals(
            setOf(DockPart.CONTROLS_ROW, DockPart.CONTROLS_ROW_CARD, DockPart.CONTROLS_ROW_TEMPO),
            dockPartsOf(cardAndTempo, dockLayoutOf(cardAndTempo, 1000.dp, isOneRow = false, metronomePanelFitsBesideCard = false)),
        )
    }

    /** Every set of rows the switches and a song can ask for, in every room a window can leave them. */
    @Test
    fun `whatever the switches and the window the dock draws each thing asked of it exactly once`() {
        val booleans = listOf(true, false)
        val everyRows = booleans.flatMap { chords ->
            booleans.flatMap { scales ->
                booleans.flatMap { tempo ->
                    booleans.map { chip -> DockRows(hasChordRow = chords, hasScaleRow = scales, hasTempo = tempo, hasInstrumentChip = chip && !chords) }
                }
            }
        }.distinct()
        everyRows.forEach { rows ->
            booleans.forEach { isOneRow ->
                booleans.forEach { scalesFit ->
                    booleans.forEach { fitsPagerBar ->
                        booleans.forEach { panelFits ->
                            listOf(0.dp, 1000.dp).forEach { budget ->
                                val layout = dockLayoutOf(
                                    rows = rows,
                                    budget = budget,
                                    isOneRow = isOneRow,
                                    scalesFitBesideControls = scalesFit,
                                    controlsFitPagerBar = fitsPagerBar,
                                    metronomePanelFitsBesideCard = panelFits,
                                )
                                val parts = dockPartsOf(rows, layout)
                                val case = "$rows as $layout draws $parts"
                                assertEquals(if (rows.hasTempo) 1 else 0, parts.count { it in tempoParts }, case)
                                assertEquals(if (rows.hasInstrumentCard) 1 else 0, parts.count { it in cardParts }, case)
                                assertEquals(if (rows.hasChordRow) 1 else 0, parts.count { it in chordParts }, case)
                                assertEquals(if (rows.hasScaleRow) 1 else 0, parts.count { it in scaleParts }, case)
                            }
                        }
                    }
                }
            }
        }
    }

    private val tempoParts = setOf(
        DockPart.CHIP_ROW_TEMPO,
        DockPart.CONTROLS_ROW_TEMPO,
        DockPart.DIAGRAM_ROW_TEMPO,
        DockPart.METRONOME_PANEL,
        DockPart.METRONOME_PANEL_WITH_CARD,
        DockPart.PAGER_BAR_TEMPO,
    )
    private val cardParts = setOf(
        DockPart.CHIP_ROW_CARD,
        DockPart.CONTROLS_ROW_CARD,
        DockPart.DIAGRAM_ROW_CARD,
        DockPart.METRONOME_PANEL_WITH_CARD,
        DockPart.PAGER_BAR_CARD,
    )
    private val chordParts = setOf(DockPart.CHIP_ROW_CHORDS, DockPart.CHIP_ROW_CHORDS_AND_SCALES, DockPart.FULL_DIAGRAMS, DockPart.SMALL_DIAGRAMS)
    private val scaleParts = setOf(DockPart.CHIP_ROW_SCALES, DockPart.CHIP_ROW_CHORDS_AND_SCALES)
}
