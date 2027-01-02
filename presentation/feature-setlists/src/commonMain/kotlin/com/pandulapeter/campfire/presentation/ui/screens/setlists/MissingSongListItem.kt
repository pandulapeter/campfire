/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.material3.LocalTextStyle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.components.songCard.CenteredSongCardContent
import com.pandulapeter.campfire.presentation.ui.components.songCard.ListItemHeadline
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_OUTER_PADDING
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_VERTICAL_PADDING
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongListItem
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_missing_song
import com.pandulapeter.campfire.presentation.ui.components.songCard.SongCardPlaceNote
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform

/**
 * A setlist entry whose file is no longer in the library: it cannot be opened, but it can still be removed, so it is
 * shown greyed out rather than silently dropped - a setlist that quietly loses a song would look like the app lost it.
 *
 * @param note What is written on the entry's place in the setlist.
 * @param onContextClick A shortcut to the row's overflow menu, as on a present song's row ([SongListItem]). It is a
 *   right click and a long press alone rather than a clickable, since a tap has nothing to open and a clickable would
 *   offer one to a screen reader all the same.
 */
@Composable
internal fun MissingSongListItem(
    modifier: Modifier = Modifier,
    index: Int,
    indexDigits: Int,
    songFileName: String,
    note: String = "",
    cardPadding: PaddingValues = PaddingValues(horizontal = SONG_CARD_OUTER_PADDING, vertical = SONG_CARD_VERTICAL_PADDING),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shadowElevation: Dp = 0.dp,
    onContextClick: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
) = Surface(
    modifier = modifier.fillMaxWidth().padding(cardPadding).alpha(0.5f),
    shape = MaterialTheme.shapes.medium,
    color = containerColor,
    shadowElevation = shadowElevation,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val currentOnContextClick by rememberUpdatedState(onContextClick)
    CenteredSongCardContent(
        modifier = Modifier.onContextClick(onContextClick).then(
            if (onContextClick == null || isDesktopPlatform) {
                Modifier
            } else {
                Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnContextClick?.invoke()
                        },
                    )
                }
            },
        ),
        number = index + 1,
        numberDigits = indexDigits,
        actions = actions,
        headlineContent = {
            ListItemHeadline(title = FollowedName.shownFileName(songFileName), isSearched = false)
        },
        supportingContent = {
            Text(
                text = stringResource(Res.string.setlists_missing_song),
                fontStyle = FontStyle.Italic,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = LocalTextStyle.current.fontSize.shrinkToFit(),
            )
        },
        labelsContent = if (note.isBlank()) null else ({ SongCardPlaceNote(note) }),
    )
}
