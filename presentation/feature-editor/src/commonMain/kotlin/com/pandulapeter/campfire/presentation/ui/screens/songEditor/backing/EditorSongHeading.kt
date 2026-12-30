/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.model.displayTitle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.visual_add_artist
import com.pandulapeter.campfire.presentation.resources.visual_add_title
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import org.jetbrains.compose.resources.painterResource

/**
 * What the song is called and who it is by, at the head of the Visual pane's page, as the [session]'s draft says it: the
 * title as the whole app names it, its subtitle after it. A press on either opens the Edit song details form on its
 * field ([onEdit]); one the song does not have asks for it. Null [onEdit] leaves the two as plain text.
 */
@Composable
internal fun EditorSongHeading(
    session: BackingSession,
    onEdit: ((Field) -> Unit)?,
    contentPadding: PaddingValues,
) {
    val text by session.draft.text.collectAsStateWithLifecycle()
    val read = text ?: return
    val metadata = remember(session, read) { session.draft.readingOf(read).song.metadata }
    Column(
        modifier = Modifier.fillMaxWidth().padding(contentPadding).padding(horizontal = 16.dp - LINE_PADDING),
    ) {
        HeadingLine(
            name = if (metadata.title.isNullOrBlank()) "" else metadata.displayTitle(fallback = ""),
            addLabel = stringResource(Res.string.visual_add_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            onEdit = onEdit?.let { { it(Field.TITLE) } },
        )
        HeadingLine(
            name = metadata.artist?.takeIf { it.isNotBlank() }.orEmpty(),
            addLabel = stringResource(Res.string.visual_add_artist),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            onEdit = onEdit?.let { { it(Field.ARTIST) } },
        )
    }
}

/** [name], wrapped rather than cut, with a pencil saying that it can be pressed; the [addLabel] where it is empty. */
@Composable
private fun HeadingLine(
    name: String,
    addLabel: String,
    style: TextStyle,
    color: Color,
    onEdit: (() -> Unit)?,
) = AnimatedContent(
    targetState = name,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    contentKey = { it.isEmpty() },
) { shown ->
    val isMissing = shown.isEmpty()
    if (!isMissing || onEdit != null) {
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .then(if (onEdit == null) Modifier else Modifier.clickable(onClickLabel = stringResource(Res.string.song_details_metadata_edit), role = Role.Button, onClick = onEdit))
                .heightIn(min = LINE_HEIGHT)
                .padding(horizontal = LINE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f, fill = false),
                text = if (isMissing) addLabel else shown,
                style = if (isMissing) style else nameStyle(shown, style),
                color = if (isMissing) MaterialTheme.colorScheme.primary else color,
            )
            if (!isMissing && onEdit != null) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(Res.drawable.ic_edit),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** How far a line's ripple reaches past its words, which stand on the page's own margin. */
private val LINE_PADDING = 8.dp

/** A finger's, since the two lines stand right under each other. */
private val LINE_HEIGHT = 48.dp
