/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.edit.TabProblem
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_info
import com.pandulapeter.campfire.presentation.resources.tab_silent
import com.pandulapeter.campfire.presentation.resources.tab_silent_bars
import com.pandulapeter.campfire.presentation.resources.tab_silent_reasons
import com.pandulapeter.campfire.presentation.resources.tab_silent_staves
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblem
import com.pandulapeter.campfire.presentation.ui.chordProField.text
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import org.jetbrains.compose.resources.painterResource

/**
 * Where a tab has bars that stay silent ([LocalTabProblems]): a chip opening the reasons, each with its bars and what to
 * do about it. It says "Silent" where no bar of the tab plays, standing in the play chip's place; after the play and the
 * style of a tab that plays in part it is its mark alone. Shows nothing for a tab that plays whole, or for anything else.
 */
@Composable
internal fun TabSilenceChip(
    modifier: Modifier = Modifier,
    place: BackingPlace?,
    style: TextStyle,
) {
    val problems = LocalTabProblems.current.at(place)
    if (place == null || problems.isEmpty()) return
    val isWhollySilent = LocalGridBacking.current?.styleOf(place) == null
    var isOpen by remember(place) { mutableStateOf(false) }
    val label = stringResource(Res.string.tab_silent_reasons)
    CampfireTooltip(modifier = modifier.padding(start = CHIP_GAP), label = label) {
        StyleChipSurface(
            description = label,
            clickLabel = null,
            isSelected = null,
            onClick = {
                println("Silent tab explained: ${problems.joinToString { it.kind.name.lowercase() }}")
                isOpen = true
            },
        ) {
            Icon(
                modifier = Modifier.size(lineHeightOf(style)),
                painter = painterResource(Res.drawable.ic_info),
                contentDescription = null,
            )
            if (isWhollySilent) Text(modifier = Modifier.padding(start = 4.dp), text = stringResource(Res.string.tab_silent), style = style, maxLines = 1)
        }
    }
    if (isOpen) TabSilenceSheet(title = label, problems = problems, onDismiss = { isOpen = false })
}

/** The reasons of [TabSilenceChip], each under the bars or the staves it is said of where it is not said of the whole tab. */
@Composable
private fun TabSilenceSheet(
    title: String,
    problems: List<TabProblem>,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = title,
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        problems.forEach { problem ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                placeOf(problem)?.let { Text(text = it, style = MaterialTheme.typography.titleSmall) }
                Text(
                    text = FieldProblem.Reason.ChordPro(problem.kind).text(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The bars or the staves [problem] is said of, or null where it is said of the whole tab. */
@Composable
private fun placeOf(problem: TabProblem): String? = when {
    problem.bars.isNotEmpty() -> pluralTextResource(Res.plurals.tab_silent_bars, problem.bars.size, problem.bars.asRanges())
    problem.systems.isNotEmpty() -> pluralTextResource(Res.plurals.tab_silent_staves, problem.systems.size, problem.systems.asRanges())
    else -> null
}

/** These ascending numbers as text, three or more in a row as their first and last: `1, 3–5, 8, 9`. */
internal fun List<Int>.asRanges(): String {
    val runs = mutableListOf<IntRange>()
    forEach { number -> if (runs.lastOrNull()?.last == number - 1) runs[runs.lastIndex] = runs.last().first..number else runs += number..number }
    val separator = listSeparator()
    return runs.joinToString(separator) { run -> if (run.last - run.first < 2) run.joinToString(separator) else "${run.first}–${run.last}" }
}

private val CHIP_GAP = 8.dp
