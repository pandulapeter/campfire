/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.chordpro.model.ChordProLink
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.components.fadingHorizontalEdges
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.songInfo.SongInfoButtonsRow
import com.pandulapeter.campfire.presentation.ui.songInfo.rememberSongInfoAttachments

/**
 * The links and the attachments of [song], read from its [songText], beside the app bar's title: a shortcut to what the
 * About the song sheet lists, scrolling sideways and fading out at both ends where there are more than fit. Crossfades
 * with the title as another song arrives, and is nothing at all for a song without any. A
 * window resized across the room they need, or their switch in the Preferences flipped, fades and folds them.
 *
 * @param isOffered Whether the bar has the room for them and [song] is the library's: an import preview's is not yet, and
 *   its title opens no sheet either.
 */
@Composable
internal fun AppBarLinks(
    holders: SongDetailsHolders,
    song: Song?,
    songText: String?,
    isOffered: Boolean,
    isReadOnly: Boolean,
    userPreferences: UserPreferences?,
) = AnimatedVisibility(
    visible = isOffered && userPreferences?.areTitleLinksShown != false,
    enter = fadeIn() + expandHorizontally(),
    exit = fadeOut() + shrinkHorizontally(),
) {
    val areAttachmentsEnabled = userPreferences?.isAttachmentsEnabled != false
    val linkedSong = remember(song, songText, areAttachmentsEnabled) { linkedSongOf(song, songText, areAttachmentsEnabled) }
    AnimatedContent(
        targetState = linkedSong,
        // The same song read again (a link added, an attachment synced in) changes in place.
        contentKey = { it?.song?.fileName },
        contentAlignment = Alignment.CenterEnd,
        transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
    ) { shown ->
        if (shown != null) {
            val scrollState = rememberScrollState()
            SongInfoButtonsRow(
                modifier = Modifier
                    .padding(start = LINKS_GAP)
                    .fadingHorizontalEdges(
                        scrolledFromStart = { scrollState.value },
                        scrolledFromEnd = { scrollState.maxValue - scrollState.value },
                        backgroundColor = MaterialTheme.colorScheme.background,
                    )
                    .horizontalScroll(scrollState),
                links = shown.links,
                attachments = shown.attachments,
                info = rememberSongInfoAttachments(
                    songAttachmentEditing = holders.songAttachmentEditing,
                    songMetadataEditing = holders.songMetadataEditing,
                    song = shown.song,
                    target = SongEditTarget.File(shown.song.fileName),
                    isReadOnly = isReadOnly,
                    isEnabled = areAttachmentsEnabled,
                ),
                onOpenLink = { url ->
                    println("App bar: song link")
                    holders.openUrl(url)
                },
            )
        }
    }
}

/** A [song] with something to show beside its title. */
internal data class LinkedSong(
    val song: Song,
    val links: List<ChordProLink>,
    val attachments: List<ChordProAttachment>,
)

/**
 * What [AppBarLinks] shows of [song], null where [songText] is not read yet or names neither a link nor an attachment that
 * counts ([areAttachmentsEnabled]). Read from a scan of the directives alone, since it is worked out on the frame of a swipe.
 */
internal fun linkedSongOf(song: Song?, songText: String?, areAttachmentsEnabled: Boolean): LinkedSong? {
    if (song == null || songText == null) return null
    val metadata = ChordProParser.parseMetadata(songText)
    val attachments = if (areAttachmentsEnabled) metadata.attachments else emptyList()
    return LinkedSong(song = song, links = metadata.links, attachments = attachments).takeIf { metadata.links.isNotEmpty() || attachments.isNotEmpty() }
}

/** What parts the links from the title before them, as the key chip's own gap and the bar's part them from the chip. */
private val LINKS_GAP = 8.dp
