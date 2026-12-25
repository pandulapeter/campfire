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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.ui.components.appBar.APP_BAR_TITLE_CHEVRON_GAP
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarTitleChevron
import com.pandulapeter.campfire.presentation.ui.components.appBar.appBarTitleTouchTarget
import com.pandulapeter.campfire.presentation.ui.components.coverArt.CoverArtImage
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.coverArt.rememberSettledCoverArtUrl
import com.pandulapeter.campfire.presentation.ui.components.coverArt.APP_BAR_COVER_GAP
import com.pandulapeter.campfire.presentation.ui.components.coverArt.APP_BAR_COVER_SIZE

/**
 * The song as the text being typed names it, with its cover in front of the title the way the song details screen
 * draws it, so that an address written or changed by hand is seen before it is saved.
 *
 * The cover follows the text only once the typing has paused ([rememberSettledCoverArtUrl]). As on the song details
 * screen, the whole title is what opens the About the song sheet ([onOpenSongInfo]), the editor's own that edits the
 * text being typed, with a chevron after the title saying so ([appBarTitleTouchTarget]); the menu offers it too.
 *
 * @param isCompact Whether the bar is the compact one, while the keyboard leaves a short window.
 */
@Composable
internal fun EditorTitle(
    title: String,
    artist: String,
    coverArtUrl: String?,
    isCompact: Boolean,
    onOpenSongInfo: () -> Unit,
) = Row(
    modifier = Modifier.appBarTitleTouchTarget(
        isEnabled = true,
        onClickLabel = stringResource(Res.string.song_details_song_info),
        onClick = onOpenSongInfo,
        isCompact = isCompact,
    ),
    verticalAlignment = Alignment.CenterVertically,
) {
    val shownCoverArtUrl = rememberSettledCoverArtUrl(coverArtUrl)
    // Keyed on whether there is a cover rather than on its address, so that one address changing to another is the
    // image crossfading in its place rather than the room for it closing and opening again.
    AnimatedContent(
        targetState = shownCoverArtUrl,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        contentKey = { it != null },
    ) { url ->
        if (url != null) {
            CoverArtImage(
                modifier = Modifier.padding(end = APP_BAR_COVER_GAP).size(APP_BAR_COVER_SIZE),
                url = url,
            )
        }
    }
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f, fill = false),
                text = title,
                style = nameStyle(title, MaterialTheme.typography.titleMedium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AppBarTitleChevron(
                modifier = Modifier.padding(start = APP_BAR_TITLE_CHEVRON_GAP),
            )
        }
        Text(
            text = artist,
            style = nameStyle(artist, MaterialTheme.typography.bodySmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
