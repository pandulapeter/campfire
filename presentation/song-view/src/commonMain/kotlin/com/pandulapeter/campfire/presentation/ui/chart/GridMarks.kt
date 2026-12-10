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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The mark of each grid a lyric section is sung over, by its place among the lane's sections: 0 for the first such grid
 * in the song's order, 1 for the next, and so on (the sections of one grid sharing one), grids nothing is sung over
 * having none. A grid's head and the head of
 * every section sung over it carry the same mark ([GridMark]), so the song editor's Visual pane shows at a glance which
 * sections share a grid's bars, which the "Sung over" line under a section's head then names.
 *
 * @param environments The grid environment of each of the lane's sections, in the song's order.
 * @param sungGrids The grid environments some lyric section is sung over.
 */
internal fun gridMarksOf(environments: List<Int>, sungGrids: Set<Int>): Map<Int, Int> {
    val byEnvironment = mutableMapOf<Int, Int>()
    return environments.withIndex()
        .filter { (_, environment) -> environment in sungGrids }
        .associate { (index, environment) -> index to byEnvironment.getOrPut(environment) { byEnvironment.size } }
}

/** The marks of the song drawn ([gridMarksOf]); none but on the song editor's Visual pane. */
internal val LocalGridMarks = staticCompositionLocalOf<Map<Int, Int>> { emptyMap() }

/**
 * The dot a grid's [mark] is drawn as in a section's pill, its color one of the theme's accents in turn: a fifth grid
 * sung over takes the first's color again, the "Sung over" line still telling them apart.
 */
@Composable
internal fun GridMark(mark: Int) {
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.outline)
    Box(modifier = Modifier.size(GRID_MARK_SIZE).background(palette[mark % palette.size], CircleShape))
}

private val GRID_MARK_SIZE = 8.dp
