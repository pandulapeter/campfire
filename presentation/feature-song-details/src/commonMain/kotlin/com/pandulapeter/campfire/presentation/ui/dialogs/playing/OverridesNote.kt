/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_none
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_none_setlist
import org.jetbrains.compose.resources.painterResource

/**
 * The end of the Playing and Tempo sheets: a quiet status saying whether the song plays as its file says (and in a
 * setlist, that a change would be the setlist's alone) or, once [isAdjusted], where the change is already kept (the words Song defaults uses: the entry of the setlist
 * [setlistFileName], or the library's preferences for null, which sync), and then Move to song file, a secondary pill with
 * a file's icon, for making it the file's instead ([onMoveToSongFile], null where the file cannot take it). A state and a
 * move rather than a hint and a Save, so that nothing reads as unsaved: doing nothing keeps the change too. It scrolls with
 * the steppers, costing nothing of the sheet's pinned height, and the pill wraps under the status where the two do not fit
 * on one line.
 *
 * **It is as tall whatever it says**: a sheet stands on the window's bottom, so a row coming or going under the steppers
 * would carry the one being pressed away from under the finger. Both statuses and the pill are always measured, and only
 * the ones that apply are shown, fading in place.
 */
@Composable
internal fun OverridesNote(
    modifier: Modifier = Modifier,
    setlistFileName: String?,
    isAdjusted: Boolean,
    onMoveToSongFile: (() -> Unit)?,
) = FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Box(modifier = Modifier.padding(end = 8.dp)) {
        OverridesStatus(
            text = stringResource(if (setlistFileName == null) Res.string.song_details_overrides_none else Res.string.song_details_overrides_none_setlist),
            isShown = !isAdjusted,
        )
        OverridesStatus(text = overridesStatus(setlistFileName), isShown = isAdjusted)
    }
    FilledTonalButton(
        modifier = Modifier.shownInPlace(isAdjusted && onMoveToSongFile != null),
        onClick = { onMoveToSongFile?.invoke() },
        // The tone of the dock's outlined pills: a tonal button's own hides the outline in the dark themes, and then
        // reads as the sheet's button to press.
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        Icon(modifier = Modifier.size(ButtonDefaults.IconSize), painter = painterResource(Res.drawable.ic_attachment_document), contentDescription = null)
        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(Res.string.song_details_overrides_move))
    }
}

@Composable
private fun OverridesStatus(text: String, isShown: Boolean) = Text(
    modifier = Modifier.shownInPlace(isShown),
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/**
 * Fades what it is on in and out, its room kept. Faded out it is not placed, so that it takes no press and no focus, and
 * from the moment it starts leaving a screen reader no longer finds it.
 */
@Composable
private fun Modifier.shownInPlace(isShown: Boolean): Modifier {
    val shownAlpha by animateFloatAsState(if (isShown) 1f else 0f)
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (shownAlpha > 0f) placeable.placeWithLayer(0, 0) { alpha = shownAlpha }
        }
    }.then(if (isShown) Modifier else Modifier.clearAndSetSemantics {})
}
