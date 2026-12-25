/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.edit.ChordProRowTokens
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.visual_repeat_fewer
import com.pandulapeter.campfire.presentation.resources.visual_repeat_more
import com.pandulapeter.campfire.presentation.resources.visual_row_marks
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * The marks a chord row can hold, under its own title in the lyric chord sheet: bar lines, repeat signs, a no chord, and
 * a repeat count ([ROW_MARKS]), each written as a token of the row ([onPicked]); the [mark] the sheet is open on marked,
 * and a repeat count's count stepped below them, written as it was (`(2x)` to `(3x)`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RowMarkChips(mark: String?, onPicked: (String) -> Unit) = Column(modifier = Modifier.fillMaxWidth()) {
    val count = mark?.let(ChordProRowTokens::repeatCountOf)
    SettingsSectionTitle(
        text = stringResource(Res.string.visual_row_marks),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp),
    )
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ROW_MARKS.forEach { choice ->
            val isSelected = choice == mark || count != null && ChordProRowTokens.repeatCountOf(choice) != null
            SelectableChip(isSelected = isSelected, role = Role.RadioButton, onClick = { if (!isSelected) onPicked(choice) }) { contentColor ->
                Text(text = choice, style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr), color = contentColor)
            }
        }
    }
    AnimatedVisibility(visible = count != null) {
        val shown = count ?: return@AnimatedVisibility
        Stepper(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
            value = mark,
            isDefault = true,
            decreaseIcon = painterResource(Res.drawable.ic_subtract),
            decreaseLabel = stringResource(Res.string.visual_repeat_fewer),
            canDecrease = shown > MIN_REPEATS,
            onDecrease = { onPicked(ChordProRowTokens.withRepeatCount(mark, shown - 1)) },
            increaseIcon = painterResource(Res.drawable.ic_add),
            increaseLabel = stringResource(Res.string.visual_repeat_more),
            canIncrease = shown < MAX_REPEATS,
            onIncrease = { onPicked(ChordProRowTokens.withRepeatCount(mark, shown + 1)) },
            resetLabel = null,
            onReset = null,
        )
    }
}

/** The marks offered, as they are written: the quick buttons' bar lines and repeats, and a count a stepper then sets. */
private val ROW_MARKS = listOf("|", "|:", ":|", "%", "N.C.", "x2")

/** The fewest and most times a repeat count says, the fewest being a repeat at all. */
private const val MIN_REPEATS = 2
private const val MAX_REPEATS = 99
