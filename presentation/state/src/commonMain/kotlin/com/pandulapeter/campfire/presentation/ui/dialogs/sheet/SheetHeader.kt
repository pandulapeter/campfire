/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import org.jetbrains.compose.resources.painterResource

/**
 * The top of every sheet: what it is about, and a close button. A sheet whose list grows past the screen covers the
 * whole of it once it is dragged up, and a sheet that fills the screen has no scrim left to tap and no edge that looks
 * like it could be dragged back down, so the button is on the short sheets too, where the next one opened may not be
 * short. A sheet about one song or one setlist names it in the subtitle ([songLabel], or the setlist's title), even
 * where the screen behind it is that very song: it is opened from rows of other lists as readily as from the thing
 * itself, and one that named what its boxes are about only some of the time would read as two different sheets. A sheet
 * that cannot be dismissed ([onClose] null) has no close button, only its actions. Icon buttons side by side among the
 * [actions] reach into each other as a screen's bar's do (`Modifier.overlappingAction`, the later into the one before).
 */
@Composable
internal fun SheetHeader(
    title: String,
    subtitle: String,
    titleMaxLines: Int,
    titleEdit: TitleEdit?,
    actions: (@Composable RowScope.(close: () -> Unit) -> Unit)?,
    onClose: (() -> Unit)?,
    onActionDone: () -> Unit,
) = Row(
    // An action at the end sits as far from the edge as the close button does from the start.
    modifier = Modifier.fillMaxWidth().padding(start = if (onClose == null) 16.dp else 4.dp, end = if (actions == null) 16.dp else 4.dp, top = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (onClose != null) {
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_clear),
            label = stringResource(Res.string.close),
            onClick = onClose,
        )
    }
    Column(
        modifier = Modifier.weight(1f),
    ) {
        if (titleEdit == null) {
            SheetTitle(title = title, titleMaxLines = titleMaxLines)
        } else {
            CampfireTooltip(label = titleEdit.label) {
                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClickLabel = titleEdit.label, role = Role.Button, onClick = titleEdit.onClick)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SheetTitle(modifier = Modifier.weight(1f, fill = false), title = title, titleMaxLines = titleMaxLines)
                    Icon(
                        modifier = Modifier.padding(start = 6.dp).size(18.dp),
                        painter = painterResource(Res.drawable.ic_edit),
                        contentDescription = titleEdit.label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = nameStyle(subtitle, MaterialTheme.typography.bodyMedium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (actions != null) {
        // Header actions need the same readable size as the title while retaining button label weight and spacing.
        val typography = MaterialTheme.typography
        val actionTypography = remember(typography) {
            typography.copy(labelLarge = typography.labelLarge.copy(fontSize = 16.sp, lineHeight = 24.sp))
        }
        MaterialTheme(typography = actionTypography) { actions(onActionDone) }
    }
}

@Composable
private fun SheetTitle(modifier: Modifier = Modifier, title: String, titleMaxLines: Int) = Text(
    modifier = modifier.semantics { heading() },
    text = title,
    style = nameStyle(title, MaterialTheme.typography.titleMedium),
    maxLines = if (canWrap(title)) maxOf(titleMaxLines, 2) else 1,
    overflow = TextOverflow.Ellipsis,
    // Many languages name a sheet at greater length than a phone has room for between its buttons, and a large text size
    // does it in every language.
    autoSize = ShrinkToFit(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize, wrapsFirst = titleMaxLines > 1),
)

/**
 * Whether a line of [title] can end anywhere but between two letters of a word: at a blank or a dash, or in a script written
 * without blanks. A title that is one word, wider than its room at the smallest size, would otherwise be broken inside it,
 * which reads worse than an ellipsis at its end.
 */
internal fun canWrap(title: String) = title.trim().any { character ->
    character.isWhitespace() || character.category == CharCategory.DASH_PUNCTUATION || character == SOFT_HYPHEN || character == ZERO_WIDTH_SPACE ||
        SCRIPTS_WITHOUT_BLANKS.any { character in it }
}

private const val SOFT_HYPHEN = '\u00AD'
private const val ZERO_WIDTH_SPACE = '\u200B'

/** Thai, kana and the ideographs, Korean (which has blanks, but may be broken at any syllable), and the compatibility ideographs. */
private val SCRIPTS_WITHOUT_BLANKS = listOf('\u0E00'..'\u0E7F', '\u3040'..'\u9FFF', '\uAC00'..'\uD7AF', '\uF900'..'\uFAFF')
