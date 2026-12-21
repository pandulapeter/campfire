/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songFilters

import com.pandulapeter.campfire.presentation.ui.components.SearchableText
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.labels.TAG_GAP
import com.pandulapeter.campfire.presentation.ui.components.labels.TagIcon
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isUnspecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.grouped

/**
 * One value of a filter group: what it is called, how many songs it still leaves, and whether it is on. The count is
 * part of the chip rather than a line under the group, since the number is what tells a tag worth picking from one
 * that would leave a single song on screen.
 *
 * A value the other group has counted down to nothing is disabled rather than left out (see `ScreenData.tags`): the
 * chips hold still while the other group changes, and picking it would only empty the list. One that is already on
 * stays enabled whatever its count, since a filter that is on has to be possible to turn off.
 *
 * It is a [SelectableChip], for the reason that one exists.
 *
 * @param leadingIcon What the chip is, the mark a tag or a language carries wherever it is drawn: the song picker lists
 *   the two in one row, where nothing else tells them apart, and the song filters give them the same marks, a tag's
 *   being where its color is painted.
 * @param leadingIconFill The color a tag was given, painted inside its mark ([TagIcon]); unspecified for none.
 * @param maxLabelWidth How much of a name is shown, which somebody may have typed at any length; unspecified for one of
 *   the app's own, which large text would otherwise cut.
 */
@Composable
fun CountedFilterChip(
    modifier: Modifier = Modifier,
    label: String,
    songCount: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    leadingIcon: Painter? = null,
    leadingIconFill: Color = Color.Unspecified,
    maxLabelWidth: Dp = MAX_TAG_WIDTH,
) {
    val isEnabled = songCount > 0 || isSelected
    val colors = FilterChipDefaults.filterChipColors()
    SelectableChip(
        modifier = modifier,
        isSelected = isSelected,
        isEnabled = isEnabled,
        role = Role.Checkbox,
        onClick = onClick,
    ) { contentColor ->
        if (leadingIcon != null) {
            Crossfade(targetState = isSelected) { isChecked ->
                TagIcon(
                    modifier = Modifier.padding(end = CHIP_ICON_GAP).size(FilterChipDefaults.IconSize),
                    painter = leadingIcon,
                    fill = if (isEnabled || leadingIconFill.isUnspecified) leadingIconFill else leadingIconFill.copy(alpha = DISABLED_FILL_ALPHA),
                    tint = animateColorAsState(
                        when {
                            !isEnabled -> colors.disabledLeadingIconColor
                            isChecked -> colors.selectedLeadingIconColor
                            else -> colors.leadingIconColor
                        }
                    ).value,
                )
            }
        }
        SearchableText(
            modifier = Modifier.widthIn(max = maxLabelWidth),
            text = label,
            style = nameStyle(label, MaterialTheme.typography.labelLarge),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // The chip is held to the width its animateBounds is travelling through, so a count gaining a digit gets less
        // room than it needs until the chip has grown: wrapped, it would stack its digits for those frames. Unwrapped,
        // the extra digit draws over the chip's end padding instead.
        Text(
            modifier = Modifier.padding(
                start = TAG_GAP,
                top = 2.dp,
            ),
            text = songCount.grouped(),
            style = MaterialTheme.typography.labelSmall,
            color = if (isEnabled) MaterialTheme.colorScheme.onSurfaceVariant else colors.disabledLabelColor,
            softWrap = false,
            maxLines = 1,
            overflow = TextOverflow.Visible,
        )
    }
}

internal val MAX_TAG_WIDTH = 160.dp

private val CHIP_ICON_GAP = 8.dp

/** What Material dims a disabled chip's content to, which a color inside its mark has to follow too. */
private const val DISABLED_FILL_ALPHA = 0.38f
