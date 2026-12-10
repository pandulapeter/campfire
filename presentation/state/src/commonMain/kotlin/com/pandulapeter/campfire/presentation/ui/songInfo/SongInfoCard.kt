/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_info
import com.pandulapeter.campfire.presentation.resources.ic_next
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.components.scaled
import org.jetbrains.compose.resources.painterResource

/**
 * What the song is, in the editor's preview and at the head of its Visual pane, folded into one line that opens the
 * About the song sheet ([onOpen], the one song details' title opens, over the text being typed): its title, its artist,
 * its key, and its tempo as [metadata] names them, else "About the song". A tile of the sheet's own look, its chevron
 * saying where a press leads, so that the song starts on the first screen of a phone rather than under the card's tiles.
 * It never unfolds in place: every editor behind the tiles is the sheet's.
 */
@Composable
fun SongInfoCard(
    modifier: Modifier = Modifier,
    metadata: ChordProMetadata,
    onOpen: (() -> Unit)?,
    fontScale: Float,
) {
    val label = stringResource(Res.string.song_details_song_info)
    val summary = songSummaryOf(metadata).takeIf { it.isNotEmpty() }?.joinIsolated(" · ") ?: label
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(songInfoTileShape(0, 1))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (onOpen == null) Modifier else Modifier.clickable(onClickLabel = label, role = Role.Button, onClick = onOpen))
            .padding(start = TILE_PADDING * fontScale, top = TILE_VERTICAL_PADDING * fontScale, bottom = TILE_VERTICAL_PADDING * fontScale),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.padding(end = TILE_CHEVRON_PADDING * fontScale).size(TILE_CHEVRON_SIZE * fontScale),
            painter = painterResource(Res.drawable.ic_info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            modifier = Modifier.weight(1f),
            text = summary,
            style = MaterialTheme.typography.bodyLarge.scaled(fontScale),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            modifier = Modifier.padding(horizontal = TILE_CHEVRON_PADDING * fontScale).size(TILE_CHEVRON_SIZE * fontScale),
            painter = painterResource(Res.drawable.ic_next),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What the card's line names of the song, in its order: the title, the artist, the key, and the tempo, each where written. */
@Composable
private fun songSummaryOf(metadata: ChordProMetadata) = listOfNotNull(
    metadata.title?.takeIf { it.isNotBlank() },
    metadata.artist?.takeIf { it.isNotBlank() },
    metadata.key?.takeIf { it.isNotBlank() }?.let(ChordProNotation::keyWithAccidentalSigns),
    ChordProTempo.parse(metadata.tempo)?.let { textResource(Res.string.song_details_tempo, it.toString()) },
)
