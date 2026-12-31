/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.ui.chart.SuggestionContent
import com.pandulapeter.campfire.presentation.ui.chordProField.COMPACT_TYPING_LINE_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.only
import kotlinx.coroutines.flow.filterNotNull
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

/**
 * A card under the editor's bar offering to rewrite the text ([text], [action]), with an X putting it away ([dismissal])
 * that always keeps its own room, sliding in and out as it [isOffered].
 *
 * In [com.pandulapeter.campfire.presentation.ui.components.WarningCard]'s colors and shape, so it stands apart from the bar
 * and the field, edged like the field's text. One button row tall where its words fit beside the button in two lines, since
 * a pasted song opens with the keyboard up; [isCompact] (typing in a short window) takes the gaps around it too. Under the
 * toolbar, whose own bottom padding already matches the gap below the card, [isUnderToolbar] takes the gap above it, so the
 * card sits as far from the buttons as from the pane under it.
 *
 * It waits, unseen, while it would leave the song under it less than [songRoom] ([leavingRoomForSong]).
 */
@Composable
internal fun ColumnScope.SongOffer(
    isOffered: Boolean,
    text: String,
    action: String,
    onAction: () -> Unit,
    dismissal: String,
    onDismiss: () -> Unit,
    contentPadding: PaddingValues,
    songRoom: TextUnit,
    isCompact: Boolean,
    isUnderToolbar: Boolean,
) {
    val gap by animateDpAsState(if (isCompact) 0.dp else 8.dp)
    val topGap by animateDpAsState(if (isCompact || isUnderToolbar) 0.dp else 4.dp)
    AnimatedVisibility(visible = isOffered) {
        Surface(
            modifier = Modifier
                .leavingRoomForSong(songRoom, contentPadding)
                .fillMaxWidth()
                .padding(contentPadding.only(start = true, end = true))
                .padding(start = 16.dp, end = 16.dp, top = topGap, bottom = gap),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(modifier = Modifier.padding(end = 4.dp)) {
                SuggestionContent(
                    modifier = Modifier.weight(1f),
                    text = text,
                    textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    action = action,
                    onAction = onAction,
                    textPadding = 4.dp,
                )
                CampfireIconButton(icon = painterResource(Res.drawable.ic_clear), label = dismissal, onClick = onDismiss)
            }
        }
    }
}

/**
 * Folds the card away while the height its column has left for it and the song, over the bottom inset of [contentPadding]
 * (the keyboard, under which the panes run on), would leave the song less than [songRoom]. The card is measured as tall as
 * it is all the while, so that it comes back as soon as there is room for it.
 */
@Composable
private fun Modifier.leavingRoomForSong(songRoom: TextUnit, contentPadding: PaddingValues): Modifier {
    var hasRoom by remember { mutableStateOf<Boolean?>(null) }
    val shown = remember { Animatable(1f) }
    LaunchedEffect(shown) {
        var isFirst = true
        snapshotFlow { hasRoom }.filterNotNull().collect {
            val target = if (it) 1f else 0f
            if (isFirst) shown.snapTo(target) else shown.animateTo(target)
            isFirst = false
        }
    }
    return clipToBounds().layout { measurable, constraints ->
        val card = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        hasRoom = constraints.maxHeight - contentPadding.calculateBottomPadding().roundToPx() - card.height >= songRoom.roundToPx()
        layout(card.width, (card.height * shown.value).roundToInt()) {
            if (shown.value > 0f) card.place(0, 0)
        }
    }
}

/**
 * The least an offer leaves of the song it is about. Over a keyboard ([isTyping]) that is four lines of the Text pane
 * ([isFieldShown]) as it is typed into ([isCompact]), or the values pinned over the Visual one with a line and its chords
 * under them. With the keyboard down one line does, the song being scrolled rather than typed into, since there is no other
 * time the offer could wait for.
 */
internal fun roomUnderOffers(isTyping: Boolean, isFieldShown: Boolean, isCompact: Boolean) =
    (if (isTyping) 4 else 1) * if (isFieldShown && isCompact) COMPACT_TYPING_LINE_HEIGHT else 24.sp
